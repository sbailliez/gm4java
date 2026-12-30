/*
 * Copyright (c) 2011 Original Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.sokwelabs.gmagick4j.ffm.generator;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal zero-dependency RFC 8259 JSON parser used for reading Clang AST dumps and the declarative Wand API manifest.
 */
public final class MinimalJson {
    private static final int HEX_DIGITS = 4;
    private static final int HEX_RADIX = 16;

    private final String input;
    private int pos;

    private MinimalJson(String input) {
        this.input = input;
    }

    /**
     * Parses a JSON document into standard Java values ({@link Map}, {@link List}, {@link String}, {@link Long},
     * {@link Double}, {@link Boolean}, or {@code null}).
     *
     * @param json
     *            JSON text
     * @return parsed root value
     * @throws IllegalArgumentException
     *             if the input is not valid JSON
     */
    public static @Nullable Object parse(String json) {
        MinimalJson parser = new MinimalJson(json);
        parser.skipWhitespace();
        Object value = parser.parseValue();
        parser.skipWhitespace();
        if (parser.pos != parser.input.length()) {
            throw parser.error("Unexpected trailing character");
        }
        return value;
    }

    /**
     * Parses a JSON object document.
     *
     * @param json
     *            JSON object text
     * @return parsed object map preserving key insertion order
     * @throws IllegalArgumentException
     *             if the input is not a valid JSON object
     */
    @SuppressWarnings("unchecked")
    public static Map<String, @Nullable Object> parseObject(String json) {
        Object value = parse(json);
        if (value instanceof Map<?, ?> map) {
            return (Map<String, @Nullable Object>) map;
        }
        throw new IllegalArgumentException("Expected JSON object at root");
    }

    private @Nullable Object parseValue() {
        skipWhitespace();
        if (pos >= input.length()) {
            throw error("Unexpected end of input");
        }
        char ch = input.charAt(pos);
        return switch (ch) {
            case '{' -> parseObjectValue();
            case '[' -> parseArrayValue();
            case '"' -> parseString();
            case 't' -> parseLiteral("true", true);
            case 'f' -> parseLiteral("false", false);
            case 'n' -> parseLiteral("null", null);
            default -> {
                if (ch == '-' || (ch >= '0' && ch <= '9')) {
                    yield parseNumber();
                }
                throw error("Unexpected character: '" + ch + "'");
            }
        };
    }

    private Map<String, @Nullable Object> parseObjectValue() {
        pos++;
        Map<String, @Nullable Object> map = new LinkedHashMap<>();
        skipWhitespace();
        if (peek('}')) {
            pos++;
            return map;
        }
        while (true) {
            skipWhitespace();
            if (!peek('"')) {
                throw error("Expected string key in object");
            }
            String key = parseString();
            skipWhitespace();
            expect(':');
            Object value = parseValue();
            map.put(key, value);
            skipWhitespace();
            if (peek(',')) {
                pos++;
            } else if (peek('}')) {
                pos++;
                return map;
            } else {
                throw error("Expected ',' or '}' in object");
            }
        }
    }

    private List<@Nullable Object> parseArrayValue() {
        pos++;
        List<@Nullable Object> list = new ArrayList<>();
        skipWhitespace();
        if (peek(']')) {
            pos++;
            return list;
        }
        while (true) {
            list.add(parseValue());
            skipWhitespace();
            if (peek(',')) {
                pos++;
            } else if (peek(']')) {
                pos++;
                return list;
            } else {
                throw error("Expected ',' or ']' in array");
            }
        }
    }

    private String parseString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < input.length()) {
            char ch = input.charAt(pos++);
            if (ch == '"') {
                return sb.toString();
            }
            if (ch == '\\') {
                sb.append(parseEscape());
            } else if (ch < ' ') {
                throw error("Unescaped control character in string");
            } else {
                sb.append(ch);
            }
        }
        throw error("Unterminated string literal");
    }

    private char parseEscape() {
        if (pos >= input.length()) {
            throw error("Unterminated escape sequence");
        }
        char esc = input.charAt(pos++);
        return switch (esc) {
            case '"', '\\', '/' -> esc;
            case 'b' -> '\b';
            case 'f' -> '\f';
            case 'n' -> '\n';
            case 'r' -> '\r';
            case 't' -> '\t';
            case 'u' -> parseUnicodeEscape();
            default -> throw error("Invalid escape sequence: \\" + esc);
        };
    }

    private char parseUnicodeEscape() {
        if (pos + HEX_DIGITS > input.length()) {
            throw error("Incomplete unicode escape");
        }
        String hex = input.substring(pos, pos + HEX_DIGITS);
        pos += HEX_DIGITS;
        for (int i = 0; i < hex.length(); i++) {
            char c = hex.charAt(i);
            boolean isHex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!isHex) {
                throw error("Invalid unicode escape: \\u" + hex);
            }
        }
        return (char) Integer.parseInt(hex, HEX_RADIX);
    }

    private @Nullable Object parseLiteral(String literal, @Nullable Object value) {
        if (!input.startsWith(literal, pos)) {
            throw error("Expected literal " + literal);
        }
        pos += literal.length();
        return value;
    }

    private Number parseNumber() {
        int start = pos;
        if (peek('-')) {
            pos++;
        }
        if (peek('0')) {
            pos++;
            if (pos < input.length() && input.charAt(pos) >= '0' && input.charAt(pos) <= '9') {
                throw error("Leading zero in number");
            }
        } else {
            readDigits(true);
        }
        boolean isFloat = false;
        if (peek('.')) {
            isFloat = true;
            pos++;
            readDigits(true);
        }
        if (peek('e') || peek('E')) {
            isFloat = true;
            pos++;
            if (peek('+') || peek('-')) {
                pos++;
            }
            readDigits(true);
        }
        String token = input.substring(start, pos);
        try {
            if (isFloat) {
                return Double.parseDouble(token);
            }
            return Long.parseLong(token);
        } catch (NumberFormatException e) {
            throw error("Invalid number: " + token);
        }
    }

    private void readDigits(boolean required) {
        int start = pos;
        while (pos < input.length()) {
            char ch = input.charAt(pos);
            if (ch >= '0' && ch <= '9') {
                pos++;
            } else {
                break;
            }
        }
        if (required && pos == start) {
            throw error("Expected digit");
        }
    }

    private void skipWhitespace() {
        while (pos < input.length()) {
            char ch = input.charAt(pos);
            if (ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n') {
                pos++;
            } else {
                break;
            }
        }
    }

    private boolean peek(char expected) {
        return pos < input.length() && input.charAt(pos) == expected;
    }

    private void expect(char expected) {
        if (!peek(expected)) {
            throw error("Expected '" + expected + "'");
        }
        pos++;
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at offset " + pos);
    }
}
