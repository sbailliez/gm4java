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
package dev.sokwelabs.gmagick4j.engine.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

class BatchCommandTest {

    private static final String EOL = System.lineSeparator();

    @Test
    void putsEachArgumentInQuotes() {
        assertThat(BatchCommand.format(List.of("convert", "a b", "", "c.png")))
                .isEqualTo(" \"convert\" \"a b\" \"\" \"c.png\"" + EOL);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "\"    | \"\"",
            "a\"b  | a\"\"b",
            "\"a\" | \"\"a\"\"",
            "\"\"  | \"\"\"\"",
            "a\"bc\"d | a\"\"bc\"\"d"
    })
    void doublesEachQuote(String argument, String expected) {
        assertThat(BatchCommand.format(List.of("convert", argument)))
                .isEqualTo(" \"convert\" \"" + expected + "\"" + EOL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "set", "SET", " set "})
    void refusesTheSubcommand(String subcommand) {
        assertThatThrownBy(() -> BatchCommand.format(List.of(subcommand, "-feedback", "off")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refusesNoCommandNullAndNul() {
        assertThatThrownBy(() -> BatchCommand.format(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatchCommand.format(Arrays.asList(null, "a")))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> BatchCommand.format(Arrays.asList("convert", null)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> BatchCommand.format("convert", List.of("\0a")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatchCommand.format(List.of("convert", "\0a")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "   ", "\nping", "\rping", "ping\nversion", "\0ping", "ping\0", "# comment", "  #", "\"", "a \"b\" \"c",
            "set", "set -feedback off", "  SET\t-feedback off",
            // GraphicsMagick reads each of these as "set"
            "\"set\" -feedback off", "s\"e\"t -feedback off", "\"\"set -feedback off", "se\"t\" -feedback off"
    })
    void refusesTheRawCommand(String command) {
        assertThatThrownBy(() -> BatchCommand.format(command, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"set up\" a.png", "setx a.png", "convert set", "\"C:\\my files\\a.png\"", "a #b", "a \uD83D"})
    void keepsTheRawCommand(String command) {
        assertThat(BatchCommand.format(command, List.of())).isEqualTo(command + EOL);
        assertThat(BatchCommand.format(command, List.of("a b", "c"))).isEqualTo(command + " \"a b\" \"c\"" + EOL);
    }

    /** One character for each UTF-8 length, at the first and last code point of that length. */
    @ParameterizedTest
    @ValueSource(ints = {0x1, 0x7F, 0x80, 0x7FF, 0x800, 0xFFFD, 0x10000, 0x10FFFF})
    void theLimitCountsUtf8Bytes(int codePoint) {
        String character = Character.toString(codePoint);
        int available = BatchCommand.MAX_BYTES - " \"convert\" \"\"".length() - EOL.length();
        int size = character.getBytes(StandardCharsets.UTF_8).length;
        String longest = character.repeat(available / size) + "x".repeat(available % size);

        assertThat(BatchCommand.format(List.of("convert", longest)).getBytes(StandardCharsets.UTF_8))
                .hasSize(BatchCommand.MAX_BYTES);
        assertThatThrownBy(() -> BatchCommand.format(List.of("convert", longest + "x")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("4096");
    }

    /** Java writes each half of a broken pair as one byte, so the count of 3 is on the safe side. */
    @ParameterizedTest
    @ValueSource(strings = {"\uD83D", "\uDE00", "\uD83Dx"})
    void aBrokenSurrogatePairCountsAsThreeBytes(String broken) {
        int available = BatchCommand.MAX_BYTES - " \"convert\" \"\"".length() - EOL.length();
        int size = broken.length() + 2;
        String longest = "x".repeat(available - size) + broken;
        assertThat(BatchCommand.format(List.of("convert", longest))).contains(broken);
        assertThatThrownBy(() -> BatchCommand.format(List.of("convert", "x" + longest)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
