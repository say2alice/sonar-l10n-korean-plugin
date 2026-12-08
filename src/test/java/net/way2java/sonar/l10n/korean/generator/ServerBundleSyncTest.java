/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerBundleSyncTest {

  // FR-TR-01
  @Test
  void settingKeysSkipKeysThatAlreadyHaveEnglish() {
    Map<String, String> candidates = map(
        "property.category.general", "general",
        "property.category.Go", "Go",
        "property.category.general.sonarResolve", "sonarResolve",
        "property.category.Go.General", "General",
        "property.category.Go.Go", "Go",
        "property.category.Java.JUnit", "JUnit",
        "property.sonar.exclusions.name", "Source File Exclusions",
        "property.sonar.go.file.suffixes.name", "File Suffixes",
        "property.sonar.go.file.suffixes.description", "List of suffixes",
        "property.sonar.core.serverBaseURL.description", "URL, such as <i>https://host/sonar</i>.",
        "property.sonar.issue.ignore.multicriteria.description", "Patterns.<br/>A rule key pattern",
        "property.sonar.exclusions.description", "Use a < b or a > b");
    Set<String> existing = Set.of("property.category.general", "property.category.general.sonarResolve",
        "property.category.General", "property.sonar.exclusions.name");

    assertThat(ServerBundleSync.settingKeys(candidates, existing)).containsExactly(
        Map.entry("property.category.Go", "Go"),
        Map.entry("property.category.Java.JUnit", "JUnit"),
        Map.entry("property.sonar.go.file.suffixes.name", "File Suffixes"),
        Map.entry("property.sonar.go.file.suffixes.description", "List of suffixes"),
        Map.entry("property.sonar.exclusions.description", "Use a < b or a > b"));
  }

  // NFR-QL-03
  @Test
  void bracesBecomeIcuLiterals() {
    assertThat(ServerBundleSync.icuLiteral("No braces, it's plain")).isEqualTo("No braces, it's plain");
    assertThat(ServerBundleSync.icuLiteral("Use {EMAIL_MD5} in user's URL"))
        .isEqualTo("Use '{'EMAIL_MD5'}' in user''s URL");
  }

  // FR-TR-06
  @Test
  void updateRewritesCoreCopyAndSettings(@TempDir Path dir) throws IOException {
    Path jar = dir.resolve("sonar-application-26.12.0.1.jar");
    try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(jar))) {
      entry(out, "org/sonar/l10n/core.properties", "shared=Save\nkept=Comment\nchanged=New text\n"
          + "property.category.general.sonarResolve=In-code issue resolution\n");
      entry(out, "org/sonar/l10n/authbitbucket.properties", "other=Other\n");
    }
    Path settingsJson = dir.resolve("settings.json");
    Files.writeString(settingsJson, """
        {"property.category.general": "general",
         "property.category.general.sonarResolve": "sonarResolve",
         "property.issueResolution.name": "Enable in-code issue resolution",
         "property.webapp.name": "Webapp name",
         "property.old.name": "Old setting"}
        """, StandardCharsets.UTF_8);
    Path copyDir = dir.resolve("server");
    Path settingsFile = dir.resolve("setting-definitions.properties");
    Path bundleDir = Files.createDirectories(dir.resolve("l10n"));
    Files.createDirectories(copyDir);
    BundleFile.write(copyDir.resolve("core.properties"), List.of(),
        map("shared", "Save", "kept", "Comment", "changed", "Old text"));
    BundleFile.write(settingsFile, List.of(), map("property.old.name", "Old setting"));
    BundleFile.write(bundleDir.resolve(EnglishBundleGenerator.ENGLISH_BUNDLE), List.of(),
        map("shared", "Save", "property.category.general", "General", "property.webapp.name", "Webapp name",
            "property.old.name", "Old setting"));
    BundleFile.write(bundleDir.resolve("core_ko.properties"), List.of(),
        map("shared", "옛 값", "kept", "댓글", "changed", "옛 문구"));
    BundleFile.write(bundleDir.resolve(EnglishBundleGenerator.TRANSLATION_BUNDLE), List.of(), map("shared", "저장"));

    ServerBundleSync.update(jar, settingsJson, copyDir, settingsFile, bundleDir);

    assertThat(ServerBundleSync.bundles(copyDir)).containsExactly("core");
    assertThat(BundleFile.headerValue(copyDir.resolve("core.properties"), ServerBundleSync.VERSION_HEADER))
        .isEqualTo("26.12.0.1");
    assertThat(BundleFile.readOrdered(bundleDir.resolve("core_ko.properties"))).containsExactly(
        Map.entry("shared", "저장"),
        Map.entry("kept", "댓글"),
        Map.entry("changed", "New text"),
        Map.entry("property.category.general.sonarResolve", "In-code issue resolution"));
    assertThat(BundleFile.headerValue(settingsFile, ServerBundleSync.VERSION_HEADER)).isEqualTo("26.12.0.1");
    assertThat(BundleFile.readOrdered(settingsFile)).containsExactly(
        Map.entry("property.issueResolution.name", "Enable in-code issue resolution"),
        Map.entry("property.old.name", "Old setting"));
  }

  // FR-TR-06
  @Test
  void syncCopiesSharedValuesFromTranslationFile(@TempDir Path dir) throws IOException {
    Path copyDir = Files.createDirectories(dir.resolve("server"));
    Path bundleDir = Files.createDirectories(dir.resolve("l10n"));
    BundleFile.write(copyDir.resolve("core.properties"), List.of(), map("shared", "Save", "own", "Comment"));
    BundleFile.write(bundleDir.resolve("core_ko.properties"), List.of(), map("shared", "옛 값", "own", "댓글"));
    BundleFile.write(bundleDir.resolve(EnglishBundleGenerator.TRANSLATION_BUNDLE), List.of(), map("shared", "저장"));

    ServerBundleSync.sync(copyDir, bundleDir);

    assertThat(BundleFile.readOrdered(bundleDir.resolve("core_ko.properties")))
        .containsExactly(Map.entry("shared", "저장"), Map.entry("own", "댓글"));
  }

  private static void entry(ZipOutputStream out, String name, String content) throws IOException {
    out.putNextEntry(new ZipEntry(name));
    out.write(content.getBytes(StandardCharsets.UTF_8));
    out.closeEntry();
  }

  private static Map<String, String> map(String... keysAndValues) {
    Map<String, String> map = new LinkedHashMap<>();
    for (int i = 0; i < keysAndValues.length; i += 2) {
      map.put(keysAndValues[i], keysAndValues[i + 1]);
    }
    return map;
  }
}
