/*
 * Copyright (c) 2011 Original Authors
 * Modified in 2026 by the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.engine.support;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * Checks a command and writes it as one line of {@code gm batch -escape windows}.
 */
final class BatchCommand {

    static final int MAX_BYTES = 4096;

    private static final String EOL = System.lineSeparator();
    private static final int EOL_UTF8_BYTES = EOL.getBytes(StandardCharsets.UTF_8).length;
    private static final int DEFAULT_CAPACITY = 128;
    private static final char QUOTE = '"';

    private static final int UTF8_1_BYTE_MAX = 0x7F;
    private static final int UTF8_2_BYTE_MAX = 0x7FF;
    private static final int UTF8_2_BYTES = 2;
    private static final int UTF8_3_BYTES = 3;
    private static final int UTF8_4_BYTES = 4;

    private BatchCommand() {
    }

    /** Formats a raw command, which can already contain arguments and quotes, and its other arguments. */
    static String format(String command, List<String> arguments) {
        Objects.requireNonNull(command, "Argument 'command' must not be null");
        validateRawCommand(command);
        validateArguments(arguments);
        return write(command, arguments);
    }

    /** Formats a command that has each argument in its own element. */
    static String format(List<String> command) {
        Objects.requireNonNull(command, "Argument 'command' must not be null");
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Argument 'command' must not be empty");
        }
        validateArguments(command);
        String subcommand = command.getFirst();
        if (subcommand.isBlank()) {
            throw new IllegalArgumentException("Argument 'command' must not be blank");
        }
        if (subcommand.trim().equalsIgnoreCase("set")) {
            throw new IllegalArgumentException("Command 'set' is not permitted in batch mode");
        }
        return write(null, command);
    }

    private static void validateRawCommand(String command) {
        if (command.isBlank()) {
            throw new IllegalArgumentException("Argument 'command' must not be blank");
        }
        if (command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Argument 'command' must not contain line breaks");
        }
        if (command.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Argument 'command' must not contain NUL characters");
        }
        String trimmed = command.trim();
        if (trimmed.startsWith("#")) {
            throw new IllegalArgumentException("Argument 'command' must not start with '#'");
        }
        int quotes = 0;
        for (int i = 0; i < command.length(); i++) {
            if (command.charAt(i) == QUOTE) {
                quotes++;
            }
        }
        if ((quotes & 1) != 0) {
            throw new IllegalArgumentException("Argument 'command' has unbalanced double quotes");
        }
        String firstToken = extractFirstToken(trimmed);
        if (firstToken.equalsIgnoreCase("set")) {
            throw new IllegalArgumentException("Command 'set' is not permitted in batch mode");
        }
    }

    /** Returns the first word as GraphicsMagick reads it: quotes can be anywhere in a word, and are not part of it. */
    private static String extractFirstToken(String trimmed) {
        StringBuilder token = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch == QUOTE) {
                quoted = !quoted;
            } else if (!quoted && Character.isWhitespace(ch)) {
                break;
            } else {
                token.append(ch);
            }
        }
        return token.toString();
    }

    private static void validateArguments(List<String> arguments) {
        for (String arg : arguments) {
            if (arg == null) {
                throw new NullPointerException("Command arguments must not contain null elements");
            }
            if (arg.indexOf('\0') >= 0) {
                throw new IllegalArgumentException("Command arguments must not contain NUL characters");
            }
        }
    }

    private static String write(@Nullable String command, List<String> arguments) {
        StringBuilder line = new StringBuilder(DEFAULT_CAPACITY);
        if (command != null) {
            line.append(command);
        }
        for (String s : arguments) {
            line.append(' ').append(QUOTE);
            int index = s.indexOf(QUOTE);
            if (index < 0) {
                line.append(s);
            } else {
                int start = 0;
                do {
                    line.append(s, start, index + 1).append(QUOTE);
                    start = index + 1;
                    index = s.indexOf(QUOTE, start);
                } while (index >= 0);
                if (start < s.length()) {
                    line.append(s, start, s.length());
                }
            }
            line.append(QUOTE);
        }
        if (utf8ByteLength(line) + EOL_UTF8_BYTES > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "Serialized GraphicsMagick batch command exceeds maximum length of "
                            + MAX_BYTES + " UTF-8 bytes");
        }
        line.append(EOL);
        return line.toString();
    }

    private static int utf8ByteLength(CharSequence sequence) {
        int bytes = 0;
        int length = sequence.length();
        for (int i = 0; i < length; i++) {
            char ch = sequence.charAt(i);
            if (ch <= UTF8_1_BYTE_MAX) {
                bytes++;
            } else if (ch <= UTF8_2_BYTE_MAX) {
                bytes += UTF8_2_BYTES;
            } else if (Character.isHighSurrogate(ch) && i + 1 < length
                    && Character.isLowSurrogate(sequence.charAt(i + 1))) {
                bytes += UTF8_4_BYTES;
                i++;
            } else {
                bytes += UTF8_3_BYTES;
            }
        }
        return bytes;
    }
}
