#!/usr/bin/env bash
# 서버 번들 동기화 도구를 실행합니다(문서 저장소 ADR-0027).
#
# 사용법: scripts/server-bundle.sh sync
#         scripts/server-bundle.sh update
#
# sync는 번역 파일의 값을 core_ko.properties에 다시 씁니다. 번역 파일을 고친 뒤에 실행합니다.
# update는 pom.xml의 sonarqube.version으로 공식 이미지 sonarqube:<버전>-community를 씁니다.
#   서버 jar의 core 번들로 translation/server/core.properties를 다시 쓰고 core_ko.properties를 맞춥니다.
#   임시 컨테이너를 실행해 설정 정의를 읽고 translation/setting-definitions.properties를 다시 씁니다.
#   마지막으로 영문 번들 생성기를 실행해 설정 사본을 영어 기본 번들과 번역 파일에 반영합니다.
#   임시 컨테이너는 기본 관리자 계정으로 읽고 임시 프로젝트를 하나 만들며, 끝나면 볼륨과 함께 지웁니다.
# update에는 Docker와 jq가 필요하고, 이미지를 미리 받아 둡니다. 결과 파일은 커밋합니다.
set -euo pipefail

cd "$(dirname "$0")/.."

# 설정 정의 두 응답(전역, 프로젝트)을 합쳐 후보 키와 영문 값의 JSON 객체로 만듭니다.
# 범주 키, 하위 범주 키, 설정 키 순서이며 같은 키는 처음 것만 남깁니다. 어떤 키를 남길지는 ServerBundleSync가 정합니다.
SETTINGS_FILTER='
  (.[0].definitions + .[1].definitions)
  | reduce .[] as $d ([]; if any(.[]; .key == $d.key) then . else . + [$d] end)
  | . as $defs
  | [ $defs[] | ["property.category." + .category, .category] ]
    + [ $defs[] | select((.subCategory // "") != "")
        | ["property.category." + .category + "." + .subCategory, .subCategory] ]
    + [ $defs[] | ["property." + .key + ".name", (.name // .key)],
        (select((.description // "") != "") | ["property." + .key + ".description", .description]) ]
  | reduce .[] as $p ({}; if has($p[0]) then . else .[$p[0]] = $p[1] end)
'

case "${1:-}" in
  sync)
    if [ $# -ne 1 ]; then
      echo "사용법: $0 sync" >&2
      exit 1
    fi
    ./mvnw -q test-compile exec:exec@server-sync
    ;;
  update)
    if [ $# -ne 1 ]; then
      echo "사용법: $0 update" >&2
      exit 1
    fi
    for command in docker jq curl; do
      if ! command -v "$command" > /dev/null; then
        echo "$command가 없습니다. 설치한 뒤 다시 실행하십시오" >&2
        exit 1
      fi
    done
    version=$(sed -n 's:.*<sonarqube.version>\([0-9][^<]*\)</sonarqube.version>.*:\1:p' pom.xml)
    image="sonarqube:$version-community"
    if ! docker image inspect "$image" > /dev/null 2>&1; then
      echo "이미지 $image가 없습니다. docker pull $image로 받은 뒤 다시 실행하십시오" >&2
      exit 1
    fi
    mkdir -p target
    jar="target/sonar-application-$version.jar"
    # docker cp는 큰 파일에서 멈추는 일이 있어 표준 출력으로 꺼냅니다
    docker run --rm --entrypoint cat "$image" "/opt/sonarqube/lib/sonar-application-$version.jar" > "$jar"
    echo "서버 jar: $jar"

    name="l10nkorean-settings-$$"
    trap 'docker rm -f -v "$name" > /dev/null 2>&1 || true' EXIT
    docker run -d --name "$name" -p 127.0.0.1::9000 "$image" > /dev/null
    base="http://$(docker port "$name" 9000/tcp | head -n 1)"
    echo "임시 컨테이너 $name($base)가 시작되기를 기다립니다"
    status=""
    for _ in $(seq 1 60); do
      status=$(curl -fsS "$base/api/system/status" 2> /dev/null | jq -r '.status' 2> /dev/null || true)
      if [ "$status" = "UP" ]; then
        break
      fi
      sleep 5
    done
    if [ "$status" != "UP" ]; then
      echo "임시 컨테이너가 5분 안에 시작되지 않았습니다(상태: ${status:-응답 없음})" >&2
      exit 1
    fi
    api() {
      curl -fsS -u admin:admin "$@"
    }
    api "$base/api/settings/list_definitions" > target/settings-global.json
    api -X POST "$base/api/projects/create" -d project=l10nkorean-settings -d name=l10nkorean-settings > /dev/null
    api "$base/api/settings/list_definitions?component=l10nkorean-settings" > target/settings-project.json
    jq -s "$SETTINGS_FILTER" target/settings-global.json target/settings-project.json > target/setting-definitions.json
    echo "설정 정의: 전역 $(jq '.definitions | length' target/settings-global.json), 프로젝트 $(jq '.definitions | length' target/settings-project.json), 후보 키 $(jq 'length' target/setting-definitions.json)"

    ./mvnw -q test-compile exec:exec@server-update \
      -Dserver.jar="$PWD/$jar" -Dserver.settings="$PWD/target/setting-definitions.json"
    ./mvnw -q exec:exec@generate
    ;;
  *)
    echo "사용법: $0 sync | update" >&2
    exit 1
    ;;
esac
