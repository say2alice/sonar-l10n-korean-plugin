# GitLab CI 잡(verify, release, github-release)의 빌드 이미지입니다. 잡마다 하던 도구 설치와 Toolchains 설정을 담습니다.
# 태그 규칙과 만들고 올리는 절차: 문서 저장소 docs/operations/build-env/plugin-build-image.md
# Maven과 의존성은 넣지 않습니다. Maven Wrapper와 pom.xml이 버전을 정하고 잡의 캐시가 다시 씁니다
ARG JDK_VERSION=25.0.5.1_2
FROM eclipse-temurin:${JDK_VERSION}-jdk-resolute
# unzip이 없으면 mvnw가 .tar.gz를 받아 .zip 기준으로 고정한 SHA-256 검증에 실패합니다. curl, jq는 릴리스 스크립트가 씁니다
RUN apt-get update && apt-get install -y --no-install-recommends unzip curl jq && rm -rf /var/lib/apt/lists/*
# 컴파일과 테스트의 JDK는 Toolchains로 고르므로 이미지의 JDK 25를 등록합니다
RUN mkdir -p /root/.m2 && printf '<toolchains><toolchain><type>jdk</type><provides><version>25</version></provides><configuration><jdkHome>%s</jdkHome></configuration></toolchain></toolchains>\n' "$JAVA_HOME" > /root/.m2/toolchains.xml
