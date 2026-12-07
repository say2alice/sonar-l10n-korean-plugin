/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 웹앱 `default.ts`의 `defaultMessages` 객체를 키와 값으로 읽습니다.
 *
 * <p>객체의 항목은 키와 값(26.11까지의 형식)이거나 JSON 파일을 가져온 식별자의 펼침(26.12부터의 형식)입니다. 두 형식에
 * 쓰이는 표기만 다룹니다(문서 저장소 영문 번들 생성기 설계 §2, ADR-0025). 다른 표기를 만나면 추측하지 않고 실패합니다.
 */
public final class DefaultMessagesParser {

  private static final String START = "export const defaultMessages";

  /** {@code import sharedMessages from './default/shared.json' with { type: 'json' };} 꼴의 JSON 가져오기입니다. */
  private static final Pattern JSON_IMPORT = Pattern.compile(
      "import\\s+([A-Za-z_$][\\w$]*)\\s+from\\s+(['\"])([^'\"]+\\.json)\\2");

  private final String source;
  private final Function<String, String> jsonLoader;
  private final Map<String, String> jsonImports = new HashMap<>();
  private int pos;

  private DefaultMessagesParser(String source, Function<String, String> jsonLoader) {
    this.source = source;
    this.jsonLoader = jsonLoader;
  }

  /**
   * 펼침 없이 키와 값만 담은 원본을 원본의 순서대로 읽습니다.
   *
   * @throws IllegalArgumentException 객체를 찾지 못했거나 다루지 않는 표기를 만났을 때. 펼침을 만나도 실패합니다
   */
  public static Map<String, String> parse(String source) {
    return parse(source, path -> {
      throw new IllegalArgumentException("펼친 JSON 파일을 받을 수 없습니다: " + path);
    });
  }

  /**
   * 원본의 순서대로 키와 값을 돌려줍니다. 펼친 JSON 파일의 키는 펼친 자리에 그 파일의 순서대로 둡니다.
   *
   * @param jsonLoader {@code import} 문에 적힌 상대 경로를 받아 그 JSON 파일의 내용을 돌려줍니다
   * @throws IllegalArgumentException 객체를 찾지 못했거나, 다루지 않는 표기를 만났거나, 같은 키가 두 번 나올 때
   */
  public static Map<String, String> parse(String source, Function<String, String> jsonLoader) {
    return new DefaultMessagesParser(source, jsonLoader).parseObject();
  }

  private Map<String, String> parseObject() {
    int start = source.indexOf(START);
    if (start < 0) {
      throw error("'" + START + "'를 찾지 못했습니다");
    }
    Matcher imports = JSON_IMPORT.matcher(source.substring(0, start));
    while (imports.find()) {
      jsonImports.put(imports.group(1), imports.group(3));
    }
    pos = source.indexOf('{', start);
    if (pos < 0) {
      throw error("defaultMessages 객체의 시작을 찾지 못했습니다");
    }
    pos++;
    Map<String, String> messages = new LinkedHashMap<>();
    while (true) {
      skipBlank();
      if (peek() == '}') {
        return messages;
      }
      if (source.startsWith("...", pos)) {
        pos += 3;
        spread(messages);
      } else {
        String key = readKey();
        skipBlank();
        expect(':');
        String value = readValue();
        if (messages.put(key, value) != null) {
          throw error("키가 두 번 나옵니다: " + key);
        }
      }
      skipBlank();
      if (peek() == ',') {
        pos++;
      } else if (peek() != '}') {
        throw error("값 뒤에 ',' 또는 '}'가 와야 합니다");
      }
    }
  }

  private void spread(Map<String, String> messages) {
    skipBlank();
    int begin = pos;
    while (pos < source.length() && isIdentifierPart(source.charAt(pos))) {
      pos++;
    }
    String identifier = source.substring(begin, pos);
    String path = jsonImports.get(identifier);
    if (path == null) {
      throw error("펼친 '" + identifier + "'는 JSON 파일을 가져온 식별자가 아닙니다");
    }
    // JavaScript에서는 뒤의 값이 이기지만, 조용히 하나를 고르면 원본의 실수가 번역에 숨습니다(ADR-0025)
    JsonMessagesParser.parse(path, jsonLoader.apply(path)).forEach((key, value) -> {
      if (messages.put(key, value) != null) {
        throw error("키가 두 번 나옵니다: " + key + " (" + path + ")");
      }
    });
  }

  private String readKey() {
    char c = peek();
    if (c == '\'' || c == '"') {
      return readString();
    }
    int begin = pos;
    while (pos < source.length() && isIdentifierPart(source.charAt(pos))) {
      pos++;
    }
    if (begin == pos) {
      throw error("키가 와야 합니다");
    }
    return source.substring(begin, pos);
  }

  private String readValue() {
    StringBuilder value = new StringBuilder();
    while (true) {
      skipBlank();
      value.append(readString());
      skipBlank();
      if (peek() != '+') {
        return value.toString();
      }
      pos++;
    }
  }

  private String readString() {
    char quote = peek();
    if (quote != '\'' && quote != '"' && quote != '`') {
      throw error("문자열이 와야 합니다");
    }
    pos++;
    StringBuilder text = new StringBuilder();
    while (true) {
      char c = next();
      if (c == quote) {
        return text.toString();
      }
      if (quote == '`' && c == '$' && peek() == '{') {
        throw error("백틱 문자열의 ${} 치환은 다루지 않습니다");
      }
      if (c == '\\') {
        readEscape(text);
      } else if ((c == '\n' || c == '\r') && quote != '`') {
        throw error("따옴표 문자열 안에 줄바꿈이 있습니다");
      } else {
        text.append(c);
      }
    }
  }

  private void readEscape(StringBuilder text) {
    char c = next();
    switch (c) {
      case 'n' -> text.append('\n');
      case 't' -> text.append('\t');
      case 'r' -> text.append('\r');
      case 'b' -> text.append('\b');
      case 'f' -> text.append('\f');
      case 'v' -> text.append('\u000B');
      case '0' -> {
        if (pos < source.length() && Character.isDigit(source.charAt(pos))) {
          throw error("8진수 이스케이프는 다루지 않습니다");
        }
        text.append('\0');
      }
      case '1', '2', '3', '4', '5', '6', '7', '8', '9' -> throw error("8진수 이스케이프는 다루지 않습니다");
      case 'x' -> throw error("\\x 이스케이프는 다루지 않습니다");
      case 'u' -> text.appendCodePoint(readUnicodeEscape());
      case '\r' -> {
        if (peek() == '\n') {
          pos++;
        }
      }
      case '\n' -> {
        // 줄 이음입니다. 문자열에 아무것도 더하지 않습니다
      }
      default -> text.append(c);
    }
  }

  private int readUnicodeEscape() {
    if (peek() == '{') {
      int end = source.indexOf('}', pos);
      if (end < 0) {
        throw error("\\u{...}가 닫히지 않았습니다");
      }
      int codePoint = Integer.parseInt(source.substring(pos + 1, end), 16);
      pos = end + 1;
      return codePoint;
    }
    if (pos + 4 > source.length()) {
      throw error("\\u 뒤에 16진수 네 자리가 와야 합니다");
    }
    int codePoint = Integer.parseInt(source.substring(pos, pos + 4), 16);
    pos += 4;
    return codePoint;
  }

  private void skipBlank() {
    while (pos < source.length()) {
      char c = source.charAt(pos);
      if (Character.isWhitespace(c)) {
        pos++;
      } else if (source.startsWith("//", pos)) {
        int end = source.indexOf('\n', pos);
        pos = end < 0 ? source.length() : end + 1;
      } else if (source.startsWith("/*", pos)) {
        int end = source.indexOf("*/", pos + 2);
        if (end < 0) {
          throw error("/* 주석이 닫히지 않았습니다");
        }
        pos = end + 2;
      } else {
        return;
      }
    }
  }

  private void expect(char expected) {
    if (peek() != expected) {
      throw error("'" + expected + "'가 와야 합니다");
    }
    pos++;
  }

  private char peek() {
    if (pos >= source.length()) {
      throw error("파일이 중간에 끝났습니다");
    }
    return source.charAt(pos);
  }

  private char next() {
    char c = peek();
    pos++;
    return c;
  }

  private static boolean isIdentifierPart(char c) {
    return Character.isLetterOrDigit(c) || c == '_' || c == '$';
  }

  private IllegalArgumentException error(String message) {
    int line = 1;
    for (int i = 0; i < Math.min(pos, source.length()); i++) {
      if (source.charAt(i) == '\n') {
        line++;
      }
    }
    return new IllegalArgumentException(line + "번째 줄: " + message);
  }
}
