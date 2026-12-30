/*
 * Copyright (c) 2026 the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.client;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Checks a command and writes it as one line of {@code gm batch -escape windows}, with each argument in quotes.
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

    static String format(List<String> command) {
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Command must not be empty");
        }
        String first = command.getFirst();
        if (first == null || first.isBlank()) {
            throw new IllegalArgumentException("Command must not be blank");
        }
        if (first.trim().equalsIgnoreCase("set")) {
            throw new IllegalArgumentException("Command 'set' is not permitted in batch mode");
        }
        StringBuilder line = new StringBuilder(DEFAULT_CAPACITY);
        for (String arg : command) {
            if (arg == null) {
                throw new IllegalArgumentException("Command arguments must not contain null");
            }
            if (arg.indexOf('\0') >= 0) {
                throw new IllegalArgumentException("Command arguments must not contain NUL characters");
            }
            line.append(' ').append(QUOTE);
            int idx = arg.indexOf(QUOTE);
            if (idx < 0) {
                line.append(arg);
            } else {
                int start = 0;
                do {
                    line.append(arg, start, idx + 1).append(QUOTE);
                    start = idx + 1;
                    idx = arg.indexOf(QUOTE, start);
                } while (idx >= 0);
                if (start < arg.length()) {
                    line.append(arg, start, arg.length());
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
        int len = sequence.length();
        for (int i = 0; i < len; i++) {
            char ch = sequence.charAt(i);
            if (ch <= UTF8_1_BYTE_MAX) {
                bytes++;
            } else if (ch <= UTF8_2_BYTE_MAX) {
                bytes += UTF8_2_BYTES;
            } else if (Character.isHighSurrogate(ch) && i + 1 < len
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
