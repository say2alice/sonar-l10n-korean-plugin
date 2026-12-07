/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import static org.assertj.core.api.Assertions.assertThat;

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
}
