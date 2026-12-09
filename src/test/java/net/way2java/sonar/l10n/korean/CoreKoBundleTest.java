/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/**
 * `core_ko.properties`가 jar 자리에 있고 `core` 사본의 키를 담는지 확인합니다(문서 저장소 ADR-0027). 키 동기화와 번역 검사는
 * {@link CopiedBundleTest}가 맡습니다.
 */
class CoreKoBundleTest {

  private static final String BUNDLE = "/org/sonar/l10n/core_ko.properties";

  // FR-TR-06
  @Test
  void bundleHoldsTheCopiedCoreKeys() throws IOException {
    try (InputStream in = CoreKoBundleTest.class.getResourceAsStream(BUNDLE)) {
      assertThat(in).as("%s가 있어야 합니다", BUNDLE).isNotNull();
      Properties bundle = new Properties();
      bundle.load(new InputStreamReader(in, StandardCharsets.UTF_8));
      assertThat(bundle.keySet())
          .as("%s의 키는 %s의 키와 같아야 합니다. scripts/server-bundle.sh sync를 실행하십시오", BUNDLE, Bundles.SERVER)
          .isEqualTo(Bundles.read(Bundles.SERVER.resolve("core.properties")).keySet());
    }
  }
}
