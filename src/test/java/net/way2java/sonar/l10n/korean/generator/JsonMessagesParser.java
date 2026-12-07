/*
 * Copyright (C) 2026 jangb
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package net.way2java.sonar.l10n.korean.generator;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * `defaultMessages`가 펼치는 JSON 파일을 키와 값으로 읽습니다(문서 저장소 ADR-0025).
 *
 * <p>최상위가 객체이고 값이 모두 문자열인 파일만 다룹니다. 다른 값을 만나면 추측하지 않고 실패합니다.
 */
final class JsonMessagesParser {

  private final String name;
  private final String source;
  private int pos;

  private JsonMessagesParser(String name, String source) {
    this.name = name;
    this.source = source;
  }

  /**
   * 파일에 적힌 순서대로 키와 값을 돌려줍니다.
   *
   * @param name 오류 메시지에 쓰는 파일 이름
   * @throws IllegalArgumentException JSON 객체가 아니거나 값이 문자열이 아니거나 키가 두 번 나올 때
   */
  static Map<String, String> parse(String name, String source) {
    return new JsonMessagesParser(name, source).parseObject();
  }

  private Map<String, String> parseObject() {
    skipBlank();
    expect('{');
    Map<String, String> messages = new LinkedHashMap<>();
    skipBlank();
    if (peek() == '}') {
      pos++;
      return finish(messages);
    }
    while (true) {
      skipBlank();
      String key = readString("키");
      skipBlank();
      expect(':');
      skipBlank();
      String value = readString("값");
      if (messages.put(key, value) != null) {
        throw error("키가 두 번 나옵니다: " + key);
      }
      skipBlank();
      char c = next();
      if (c == '}') {
        return finish(messages);
      }
      if (c != ',') {
        pos--;
        throw error("값 뒤에 ',' 또는 '}'가 와야 합니다");
      }
    }
  }

  private Map<String, String> finish(Map<String, String> messages) {
    skipBlank();
    if (pos < source.length()) {
      throw error("객체 뒤에 다른 내용이 있습니다");
    }
    return messages;
  }

  private String readString(String what) {
    if (peek() != '"') {
      throw error(what + "는 문자열이어야 합니다");
    }
    pos++;
    StringBuilder text = new StringBuilder();
    while (true) {
      char c = next();
      if (c == '"') {
        return text.toString();
      }
      if (c == '\\') {
        readEscape(text);
      } else if (c < 0x20) {
        throw error("문자열 안에 제어 문자가 있습니다");
      } else {
        text.append(c);
      }
    }
  }

  private void readEscape(StringBuilder text) {
    char c = next();
    switch (c) {
      case '"', '\\', '/' -> text.append(c);
      case 'b' -> text.append('\b');
      case 'f' -> text.append('\f');
      case 'n' -> text.append('\n');
      case 'r' -> text.append('\r');
      case 't' -> text.append('\t');
      case 'u' -> {
        if (pos + 4 > source.length()) {
          throw error("\\u 뒤에 16진수 네 자리가 와야 합니다");
        }
        text.append((char) Integer.parseInt(source.substring(pos, pos + 4), 16));
        pos += 4;
      }
      default -> throw error("JSON에 없는 이스케이프입니다: \\" + c);
    }
  }

  private void skipBlank() {
    while (pos < source.length() && Character.isWhitespace(source.charAt(pos))) {
      pos++;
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

  private IllegalArgumentException error(String message) {
    int line = 1;
    for (int i = 0; i < Math.min(pos, source.length()); i++) {
      if (source.charAt(i) == '\n') {
        line++;
      }
    }
    return new IllegalArgumentException(name + " " + line + "번째 줄: " + message);
  }
}
