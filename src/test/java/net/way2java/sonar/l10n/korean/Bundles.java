/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.way2java.sonar.l10n.korean.generator.BundleFile;
import net.way2java.sonar.l10n.korean.generator.CommercialBundleSync;
import net.way2java.sonar.l10n.korean.generator.EnglishBundleGenerator;
import net.way2java.sonar.l10n.korean.generator.ServerBundleSync;

/** 번들 검사가 함께 쓰는 파일 자리와 읽기입니다. 경로는 프로젝트 폴더 기준입니다. */
final class Bundles {

  static final Path DIR = Path.of("src/main/resources/org/sonar/l10n");
  static final Path ENGLISH = DIR.resolve(EnglishBundleGenerator.ENGLISH_BUNDLE);
  static final Path TRANSLATION = DIR.resolve(EnglishBundleGenerator.TRANSLATION_BUNDLE);
  static final Path GLOSSARY = Path.of("translation/glossary.tsv");
  static final Path KEEP_ENGLISH = Path.of("translation/keep-english.txt");
  /** 상용 에디션 서버 번들의 영문 사본입니다(문서 저장소 ADR-0016). jar에 들어가지 않습니다. */
  static final Path COMMERCIAL = Path.of("translation/commercial");
  /** Community Build 서버 jar의 `core` 번들 영문 사본입니다(문서 저장소 ADR-0027). jar에 들어가지 않습니다. */
  static final Path SERVER = Path.of("translation/server");
  /** 서버 설정 정의에서 만든 영문 사본입니다. 영문 번들 생성기가 영어 기본 번들에 이어 붙입니다(ADR-0027). */
  static final Path SETTINGS = Path.of("translation/setting-definitions.properties");

  /** 영문 사본을 두고 같은 키의 한국어 파일을 두는 서버 번들 하나입니다. */
  record Copied(String bundle, Path english, Path korean, String syncCommand) {

    Map<String, String> englishValues() {
      return read(english);
    }

    Map<String, String> koreanValues() {
      return read(korean);
    }

    String koreanName() {
      return korean.getFileName().toString();
    }
  }

  private Bundles() {
  }

  /** 키 순으로 정렬해 돌려주므로 검사 결과의 순서가 실행마다 같습니다. */
  static Map<String, String> read(Path file) {
    Map<String, String> map = new TreeMap<>();
    BundleFile.read(file).forEach((key, value) -> map.put((String) key, (String) value));
    return map;
  }

  /** Community Build 서버 번들과 상용 번들을 이 순서로 돌려줍니다. */
  static List<Copied> copiedBundles() {
    List<Copied> copied = new ArrayList<>();
    for (String bundle : ServerBundleSync.bundles(SERVER)) {
      copied.add(new Copied(bundle, SERVER.resolve(bundle + ".properties"),
          ServerBundleSync.koreanFile(DIR, bundle), "scripts/server-bundle.sh sync"));
    }
    for (String bundle : CommercialBundleSync.bundles(COMMERCIAL)) {
      copied.add(new Copied(bundle, COMMERCIAL.resolve(bundle + ".properties"),
          CommercialBundleSync.koreanFile(DIR, bundle), "scripts/commercial-bundle.sh sync"));
    }
    return copied;
  }

  static String describe(Collection<String> lines) {
    return lines.size() + "건\n" + String.join("\n", lines);
  }
}
