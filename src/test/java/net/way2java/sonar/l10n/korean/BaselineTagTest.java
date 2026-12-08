/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean;

import static org.assertj.core.api.Assertions.assertThat;

import net.way2java.sonar.l10n.korean.generator.BundleFile;
import net.way2java.sonar.l10n.korean.generator.EnglishBundleGenerator;
import net.way2java.sonar.l10n.korean.generator.ServerBundleSync;
import org.junit.jupiter.api.Test;

/** 기준 버전을 바꾸고 생성기 실행을 잊은 채 빌드되지 않게 합니다(문서 저장소 ADR-0012). */
class BaselineTagTest {

  // NFR-BD-05
  @Test
  void englishBundleWasGeneratedFromTheConfiguredTag() {
    String configured = System.getProperty("sonarqube.webapp.tag");
    assertThat(configured).as("pom.xml의 sonarqube.webapp.tag가 테스트에 전달되지 않았습니다").isNotBlank();

    String generated = BundleFile.headerValue(Bundles.ENGLISH, EnglishBundleGenerator.TAG_HEADER);

    assertThat(generated)
        .as("영어 기본 번들은 %s에서 만들어졌고 pom.xml은 %s입니다. scripts/english-bundle.sh generate를 실행하십시오",
            generated, configured)
        .isEqualTo(configured);
  }

  // FR-TR-01
  @Test
  void serverCopiesWereTakenFromTheConfiguredVersion() {
    String configured = System.getProperty("sonarqube.version");
    assertThat(configured).as("pom.xml의 sonarqube.version이 테스트에 전달되지 않았습니다").isNotBlank();

    String core = BundleFile.headerValue(Bundles.SERVER.resolve(ServerBundleSync.CORE + ".properties"),
        ServerBundleSync.VERSION_HEADER);
    String settings = BundleFile.headerValue(Bundles.SETTINGS, ServerBundleSync.VERSION_HEADER);
    String inEnglish = BundleFile.headerValue(Bundles.ENGLISH, EnglishBundleGenerator.SETTINGS_HEADER);

    assertThat(core).as("core 사본은 %s에서 꺼냈고 pom.xml은 %s입니다. scripts/server-bundle.sh update를 실행하십시오",
        core, configured).isEqualTo(configured);
    assertThat(settings).as("설정 정의 사본은 %s에서 만들었고 pom.xml은 %s입니다. scripts/server-bundle.sh update를 실행하십시오",
        settings, configured).isEqualTo(configured);
    assertThat(inEnglish).as("영어 기본 번들에 붙인 설정 정의는 %s의 것이고 pom.xml은 %s입니다. scripts/english-bundle.sh generate를 실행하십시오",
        inEnglish, configured).startsWith(configured + " ");
  }
}
