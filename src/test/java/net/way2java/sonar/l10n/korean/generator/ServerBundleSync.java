/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Community Build 서버의 `core` 번들 영문 사본과 `core_ko.properties`를 맞추고, 서버 설정 정의에서 영문 사본을 만듭니다(문서 저장소 ADR-0027).
 *
 * <p>빌드에는 들어가지 않으며 `scripts/server-bundle.sh`가 실행합니다. 설정 정의는 스크립트가 임시 컨테이너에서 읽어 키와 영문 값의 JSON 객체로
 * 넘깁니다.
 */
public final class ServerBundleSync {

  /** 영문 사본 머리말에서 사본을 꺼낸 서버의 버전을 담는 항목의 이름입니다. 기준 태그 검사가 읽습니다. */
  public static final String VERSION_HEADER = "서버";

  /** 영문 사본을 두는 서버 번들입니다. */
  public static final String CORE = "core";

  private static final Pattern SERVER_JAR = Pattern.compile("sonar-application-(.+)\\.jar");
  private static final String CORE_ENTRY = "org/sonar/l10n/core.properties";
  private static final String CATEGORY_PREFIX = "property.category.";
  private static final Pattern HTML_TAG = Pattern.compile("</?[A-Za-z][A-Za-z0-9]*(\\s[^<>]*)?/?>");

  private ServerBundleSync() {
  }

  public static void main(String[] args) throws IOException {
    if (args.length == 3 && args[0].equals("sync")) {
      sync(Path.of(args[1]), Path.of(args[2]));
    } else if (args.length == 6 && args[0].equals("update")) {
      update(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]), Path.of(args[4]), Path.of(args[5]));
    } else {
      System.err.println("사용법: sync <영문 사본 폴더> <번들 폴더>");
      System.err.println("        update <서버 jar> <설정 정의 JSON> <영문 사본 폴더> <설정 사본 파일> <번들 폴더>");
      System.exit(2);
    }
  }

  /** `core_ko.properties`를 영문 사본과 번역 파일로 다시 씁니다. */
  static void sync(Path copyDir, Path bundleDir) {
    Map<String, String> english = BundleFile.readOrdered(copyFile(copyDir));
    if (english.isEmpty()) {
      throw new IllegalStateException("영문 사본이 없습니다: " + copyFile(copyDir));
    }
    Map<String, String> translation = translation(bundleDir);
    Path koreanFile = koreanFile(bundleDir, CORE);
    writeKorean(koreanFile, CommercialBundleSync.merge(english, BundleFile.readOrdered(koreanFile), translation));
    System.out.println(CORE + ": " + summary(english, BundleFile.readOrdered(koreanFile), translation));
  }

  /** 서버 jar의 `core` 번들과 설정 정의로 두 영문 사본을 다시 쓰고 `core_ko.properties`를 맞춥니다. */
  static void update(Path serverJar, Path settingsJson, Path copyDir, Path settingsFile, Path bundleDir)
      throws IOException {
    Matcher name = SERVER_JAR.matcher(serverJar.getFileName().toString());
    if (!name.matches()) {
      throw new IllegalArgumentException("서버 jar의 이름은 sonar-application-<버전>.jar여야 합니다: " + serverJar);
    }
    String version = name.group(1);
    Map<String, String> translation = translation(bundleDir);

    Map<String, String> core = readCore(serverJar);
    Path copyFile = copyFile(copyDir);
    Map<String, String> oldCore = BundleFile.readOrdered(copyFile);
    Files.createDirectories(copyDir);
    BundleFile.write(copyFile, List.of(
        "Community Build 서버 jar에서 꺼낸 core 번들의 영문 사본입니다. 서버 번들 동기화 도구가 씁니다. 손으로 고치지 않습니다.",
        VERSION_HEADER + ": " + version,
        "원본: lib/" + serverJar.getFileName() + "의 " + CORE_ENTRY), core);
    assertReadsBack(copyFile, core);

    // 번들에만 있는 키는 영문이 그대로인 키만 번역을 남깁니다
    Path koreanFile = koreanFile(bundleDir, CORE);
    Map<String, String> kept = TranslationSync.sync(oldCore, core, BundleFile.readOrdered(koreanFile));
    writeKorean(koreanFile, CommercialBundleSync.merge(core, kept, translation));
    System.out.println("서버: " + version);
    System.out.println(CORE + ": " + KeyDiff.between(oldCore, core).summary() + ". "
        + summary(core, BundleFile.readOrdered(koreanFile), translation));

    // 웹앱 원본의 키는 영어 기본 번들에서 이전 설정 사본의 키를 뺀 것입니다
    Map<String, String> oldSettings = BundleFile.readOrdered(settingsFile);
    Set<String> existing = new HashSet<>(BundleFile.readOrdered(bundleDir.resolve(EnglishBundleGenerator.ENGLISH_BUNDLE)).keySet());
    existing.removeAll(oldSettings.keySet());
    existing.addAll(core.keySet());
    Map<String, String> candidates = JsonMessagesParser.parse(settingsJson.getFileName().toString(),
        Files.readString(settingsJson, StandardCharsets.UTF_8));
    Map<String, String> settings = settingKeys(candidates, existing);
    BundleFile.write(settingsFile, List.of(
        "서버 설정 정의에서 만든 영문 사본입니다. 서버 번들 동기화 도구가 씁니다. 손으로 고치지 않습니다.",
        "영문 번들 생성기가 이 키를 영어 기본 번들의 웹앱 원본 키 뒤에 이어 붙입니다.",
        VERSION_HEADER + ": " + version,
        "원본: api/settings/list_definitions(전역 설정과 프로젝트 설정)"), settings);
    assertReadsBack(settingsFile, settings);
    System.out.println("설정 사본: " + KeyDiff.between(oldSettings, settings).summary() + ". 후보 "
        + candidates.size() + "키 중 " + settings.size() + "키");
  }

  /**
   * 설정 정의에서 만든 후보 키 중 영문 키가 아직 없는 키만 돌려줍니다.
   *
   * <p>후보의 범주 키는 값이 범주 이름이고(`property.category.<범주>`), 하위 범주 키는 값이 하위 범주 이름입니다
   * (`property.category.<범주>.<하위 범주>`). 웹앱은 하위 범주 키가 없으면 `property.category.<하위 범주>`를 찾으므로, 그 키가 있거나 이미 만든
   * 범주 키이면 하위 범주 키를 만들지 않습니다. 값은 {@link #icuLiteral(String)}로 바꿉니다.
   *
   * <p>HTML 태그가 있는 값은 키를 만들지 않습니다. 웹앱은 키가 없는 설정 설명만 HTML로 그리고, 키가 있으면 태그를 글자로 표시합니다.
   *
   * @param candidates 스크립트가 넘긴 후보. 범주 키, 하위 범주 키, 설정 키 순서입니다
   * @param existing 웹앱 원본과 `core` 번들에 이미 있는 키
   */
  static Map<String, String> settingKeys(Map<String, String> candidates, Set<String> existing) {
    Map<String, String> result = new LinkedHashMap<>();
    candidates.forEach((key, value) -> {
      if (existing.contains(key) || result.containsKey(key) || HTML_TAG.matcher(value).find()) {
        return;
      }
      if (isSubCategory(key, value)) {
        String fallback = CATEGORY_PREFIX + value;
        if (existing.contains(fallback) || result.containsKey(fallback)) {
          return;
        }
      }
      result.put(key, icuLiteral(value));
    });
    return result;
  }

  /**
   * 설정 정의의 문구를 웹앱이 같은 글자로 표시하는 ICU 메시지로 바꿉니다. 웹앱은 번역 키의 값을 ICU 메시지로 해석하므로 중괄호가 있으면 인자로
   * 읽힙니다. 중괄호가 있는 문구는 작은따옴표를 두 번 쓰고 중괄호를 작은따옴표로 감쌉니다.
   */
  static String icuLiteral(String text) {
    if (text.indexOf('{') < 0 && text.indexOf('}') < 0) {
      return text;
    }
    return text.replace("'", "''").replace("{", "'{'").replace("}", "'}'");
  }

  private static boolean isSubCategory(String key, String value) {
    return key.startsWith(CATEGORY_PREFIX) && !key.equals(CATEGORY_PREFIX + value) && key.endsWith("." + value);
  }

  /** 영문 사본 폴더의 번들 이름입니다. `core` 사본이 없으면 빈 목록입니다. */
  public static List<String> bundles(Path copyDir) {
    return Files.exists(copyFile(copyDir)) ? List.of(CORE) : List.of();
  }

  public static Path koreanFile(Path bundleDir, String bundle) {
    return bundleDir.resolve(bundle + "_ko.properties");
  }

  private static Path copyFile(Path copyDir) {
    return copyDir.resolve(CORE + ".properties");
  }

  static Map<String, String> readCore(Path serverJar) throws IOException {
    try (ZipFile jar = new ZipFile(serverJar.toFile())) {
      ZipEntry entry = jar.getEntry(CORE_ENTRY);
      if (entry == null) {
        throw new IllegalStateException(CORE_ENTRY + "가 없습니다: " + serverJar);
      }
      try (Reader in = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
        return BundleFile.readOrdered(in);
      }
    }
  }

  private static Map<String, String> translation(Path bundleDir) {
    Map<String, String> translation = BundleFile.readOrdered(bundleDir.resolve(EnglishBundleGenerator.TRANSLATION_BUNDLE));
    if (translation.isEmpty()) {
      throw new IllegalStateException("번역 파일이 없습니다: " + bundleDir);
    }
    return translation;
  }

  private static void writeKorean(Path file, Map<String, String> entries) {
    BundleFile.write(file, List.of(
        "Community Build 서버 core 번들의 한국어 번역입니다. 키와 순서는 서버 번들 동기화 도구가 영문 사본에 맞춥니다.",
        "번역 파일에도 있는 키는 번역 파일의 값으로 다시 쓰이므로 번역 파일에서 고칩니다. 번들에만 있는 키는 이 파일에서 값만 고칩니다.",
        "이 파일은 응답의 effectiveLocale을 ko로 만드는 데도 쓰입니다."),
        entries);
    assertReadsBack(file, entries);
  }

  private static String summary(Map<String, String> english, Map<String, String> korean,
      Map<String, String> translation) {
    long own = english.keySet().stream().filter(key -> !translation.containsKey(key)).count();
    long untranslated = english.keySet().stream()
        .filter(key -> !translation.containsKey(key) && korean.get(key).equals(english.get(key)))
        .count();
    return "%d키, 번역 파일과 같은 키 %d, 번들에만 있는 키 %d(영문 값 %d)".formatted(
        english.size(), english.size() - own, own, untranslated);
  }

  private static void assertReadsBack(Path file, Map<String, String> expected) {
    if (!BundleFile.readOrdered(file).equals(expected)) {
      throw new IllegalStateException(file + "를 다시 읽은 결과가 쓴 값과 다릅니다");
    }
  }
}
