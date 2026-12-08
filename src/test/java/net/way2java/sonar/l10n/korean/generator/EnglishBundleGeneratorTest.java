/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EnglishBundleGeneratorTest {

  private static final String DEFAULT_TS = "libs/sq-server-commons/src/l10n/default.ts";

  // ADR-0025
  @Test
  void resolvesImportPathAgainstDefaultTsFolder() {
    assertThat(EnglishBundleGenerator.resolve(DEFAULT_TS, "./default/shared.json"))
        .isEqualTo("libs/sq-server-commons/src/l10n/default/shared.json");
    assertThat(EnglishBundleGenerator.resolve(DEFAULT_TS, "../messages/shared.json"))
        .isEqualTo("libs/sq-server-commons/src/messages/shared.json");
  }

  // FR-TR-01
  @Test
  void settingsFollowWebappKeysAndWebappWins() {
    Map<String, String> webapp = new LinkedHashMap<>();
    webapp.put("a", "A");
    webapp.put("property.x.name", "Webapp X");
    Map<String, String> settings = new LinkedHashMap<>();
    settings.put("property.x.name", "Setting X");
    settings.put("property.y.name", "Setting Y");

    assertThat(EnglishBundleGenerator.withSettings(webapp, settings)).containsExactly(
        Map.entry("a", "A"), Map.entry("property.x.name", "Webapp X"), Map.entry("property.y.name", "Setting Y"));
  }
}
