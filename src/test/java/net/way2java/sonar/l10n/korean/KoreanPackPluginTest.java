/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.sonar.api.Plugin;
import org.sonar.api.SonarEdition;
import org.sonar.api.SonarQubeSide;
import org.sonar.api.internal.SonarRuntimeImpl;
import org.sonar.api.utils.Version;

class KoreanPackPluginTest {

  // FR-PK-03. 실행 환경은 지원 하한인 기준 버전입니다. 버전은 pom.xml의 sonarqube.version에서 받습니다
  @Test
  void defineRegistersNoExtension() {
    String baseline = System.getProperty("sonarqube.version");
    assertThat(baseline).as("시스템 속성 sonarqube.version").isNotBlank();
    Plugin.Context context = new Plugin.Context(
        SonarRuntimeImpl.forSonarQube(Version.parse(baseline), SonarQubeSide.SERVER, SonarEdition.COMMUNITY));

    new KoreanPackPlugin().define(context);

    assertThat(context.getExtensions()).isEmpty();
  }
}
