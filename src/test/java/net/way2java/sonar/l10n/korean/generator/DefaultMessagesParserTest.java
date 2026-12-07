/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DefaultMessagesParserTest {

  static Map<String, String> sample() throws IOException {
    try (InputStream in = DefaultMessagesParserTest.class.getResourceAsStream("/generator/default-sample.ts")) {
      return DefaultMessagesParser.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }
  }

  // NFR-BD-05
  @Test
  void readsEveryNotationInOrder() throws IOException {
    assertThat(sample()).containsExactly(
        Map.entry("about", "About"),
        Map.entry("about_x", "About {x}"),
        Map.entry("double_quoted", "Say \"hi\""),
        Map.entry("facet_might_have_more_results", "This facet might have more results."),
        Map.entry("onboarding.analysis.jsts.step.footer", "Please visit the {link} for more details."),
        Map.entry("open_in_ide.safari.not_supported.description", "Safari doesn't support it"),
        Map.entry("alerts.operator.=", "equals"),
        Map.entry("alerts.operator.!=", "is not"),
        Map.entry("metric_domain.Integration Tests", "Integration Tests"),
        Map.entry("hotspots.find_in_status_filter_x", " You can find it again."),
        Map.entry("trailing_space", "Ends with space "),
        Map.entry("since_previous_version.short", "Δ version"),
        Map.entry("since_previous_version_detailed.short", "Δ version ({0})"),
        Map.entry("with_hash", "Value with # and : and = inside"));
  }

  // NFR-BD-05
  @Test
  void rejectsTemplateSubstitution() {
    assertThatThrownBy(() -> DefaultMessagesParser.parse("export const defaultMessages = { a: `x ${y}` };"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("${}");
  }

  // NFR-BD-05
  @Test
  void rejectsUnsupportedEscapes() {
    for (String escape : new String[] {"\\x41", "\\1", "\\01"}) {
      assertThatThrownBy(() -> DefaultMessagesParser.parse("export const defaultMessages = { a: 'x" + escape + "' };"))
          .as(escape)
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("다루지 않습니다");
    }
  }

  static Map<String, String> splitSample() throws IOException {
    return DefaultMessagesParser.parse(resource("split/default.ts"), path -> {
      try {
        return resource("split/" + path.substring("./".length()));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    });
  }

  private static String resource(String name) throws IOException {
    try (InputStream in = DefaultMessagesParserTest.class.getResourceAsStream("/generator/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  // NFR-BD-05, ADR-0025
  @Test
  void readsSpreadJsonFilesInSpreadOrder() throws IOException {
    assertThat(splitSample()).containsExactly(
        Map.entry("zeta", "Zeta"),
        Map.entry("double_quoted", "Say \"hi\""),
        Map.entry("dashboard.delete_section_confirm", "Delete “{name}”?\n\nThis is permanent."),
        Map.entry("since_previous_version.short", "Δ version"),
        Map.entry("metric_domain.Integration Tests", "Integration Tests"),
        Map.entry("hotspots.find_in_status_filter_x", " You can find it again."),
        Map.entry("inline_key", "Inline"),
        Map.entry("alpha", "Alpha"),
        Map.entry("slash", "a/b"));
  }

  // ADR-0025
  @Test
  void rejectsDuplicateKeyAcrossSpreadFiles() {
    String source = """
        import a from './a.json';
        import b from './b.json';
        export const defaultMessages = { ...a, ...b };
        """;
    assertThatThrownBy(() -> DefaultMessagesParser.parse(source, path -> "{\"same\": \"x\"}"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("두 번")
        .hasMessageContaining("./b.json");
  }

  // ADR-0025
  @Test
  void rejectsSpreadOfIdentifierNotImportedFromJson() {
    String source = """
        import { helper } from './helper';
        export const defaultMessages = { ...helper };
        """;
    assertThatThrownBy(() -> DefaultMessagesParser.parse(source, path -> "{}"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("JSON 파일을 가져온 식별자가 아닙니다");
  }

  // ADR-0025
  @Test
  void rejectsNonStringJsonValue() {
    String source = """
        import a from './a.json';
        export const defaultMessages = { ...a };
        """;
    assertThatThrownBy(() -> DefaultMessagesParser.parse(source, path -> "{\"a\": {\"nested\": \"x\"}}"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("./a.json")
        .hasMessageContaining("문자열");
  }

  // ADR-0025
  @Test
  void rejectsSpreadWithoutLoader() {
    String source = """
        import a from './a.json';
        export const defaultMessages = { ...a };
        """;
    assertThatThrownBy(() -> DefaultMessagesParser.parse(source))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("받을 수 없습니다");
  }

  // NFR-BD-05
  @Test
  void rejectsDuplicateKey() {
    assertThatThrownBy(() -> DefaultMessagesParser.parse("export const defaultMessages = { a: 'x', 'a': 'y' };"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("두 번");
  }
}
