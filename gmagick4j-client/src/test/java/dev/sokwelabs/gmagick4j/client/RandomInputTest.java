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

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Fuzz tests with random inputs. The repetition number is the seed, so a failure occurs again at each run.
 */
class RandomInputTest {

    private static final int INPUTS_PER_SEED = 20_000;
    private static final List<byte[]> FRAGMENTS = List.of(
            bytes("\u00FF\u00D8\u00FF"), bytes("\u0089PNG\r\n\u001A\n"), bytes("GIF87a"), bytes("GIF89a"), bytes("RIFF"),
            bytes("WEBP"), bytes("II*\0"), bytes("MM\0*"), bytes("BM"), bytes("id=ImageMagick"), bytes("\0\0\0\u0018"),
            bytes("ftyp"), bytes("avif"), bytes("heic"), bytes("mif1"), bytes("\u00EF\u00BB\u00BF"), bytes(" \t\r\n"),
            bytes("%PDF-"), bytes("%!PS"), bytes("<svg"), bytes("<?xml"), bytes("<!--"), bytes("<!doctype html"),
            bytes("<html"), bytes("push graphic-context"));

    @RepeatedTest(10)
    void theSnifferReadsOnlyItsSlice(RepetitionInfo info) {
        Random random = new Random(info.getCurrentRepetition());
        for (int i = 0; i < INPUTS_PER_SEED; i++) {
            byte[] input = randomImage(random);
            ImageFormat format = ImageSniffer.sniff(input);
            byte[] header = Arrays.copyOf(input, Math.min(input.length, ImageSniffer.HEADER_BYTES));
            assertThat(ImageSniffer.sniff(header)).isEqualTo(format);

            // The bytes around the slice are random, and must not change the result
            int before = random.nextInt(20);
            byte[] padded = new byte[before + input.length + random.nextInt(20)];
            random.nextBytes(padded);
            System.arraycopy(input, 0, padded, before, input.length);
            assertThat(ImageSniffer.sniff(padded, before, input.length)).isEqualTo(format);
        }
    }

    /** No input that starts with the text of an active format can pass as a raster image. */
    @RepeatedTest(10)
    void anActiveFormatIsNeverSafe(RepetitionInfo info) {
        Random random = new Random(info.getCurrentRepetition());
        List<String> active = List.of("<svg", "%PDF-", "%!PS", "<html", "<!DOCTYPE html", "<?xml", "push graphic-context");
        for (int i = 0; i < INPUTS_PER_SEED; i++) {
            StringBuilder start = new StringBuilder(random.nextBoolean() ? "\u00EF\u00BB\u00BF" : "");
            start.repeat(" \t\r\n".charAt(random.nextInt(4)), random.nextInt(8));
            for (char ch : active.get(random.nextInt(active.size())).toCharArray()) {
                start.append(random.nextBoolean() ? Character.toUpperCase(ch) : Character.toLowerCase(ch));
            }
            ImageFormat format = ImageSniffer.sniff(concat(bytes(start.toString()), randomImage(random)));
            assertThat(format).isNotEqualTo(ImageFormat.UNKNOWN);
            assertThat(format.isSafeRaster()).as("%s for %s", format, start).isFalse();
        }
    }

    @RepeatedTest(10)
    void aFormattedCommandGivesTheSameArguments(RepetitionInfo info) {
        Random random = new Random(info.getCurrentRepetition());
        String alphabet = "ab \"\\'\t\r\n%#$-:[]\u00E9\u4E2D";
        for (int i = 0; i < INPUTS_PER_SEED; i++) {
            List<String> command = new ArrayList<>(List.of("convert"));
            for (int count = random.nextInt(5); count > 0; count--) {
                StringBuilder argument = new StringBuilder();
                for (int length = random.nextInt(12); length > 0; length--) {
                    argument.append(alphabet.charAt(random.nextInt(alphabet.length())));
                }
                command.add(argument.toString());
            }
            String line = BatchCommand.format(command);
            assertThat(line).endsWith(System.lineSeparator());
            assertThat(parse(line)).isEqualTo(command);
        }
    }

    /** Reads a line as {@code gm batch -escape windows} does: two quotes in a quoted argument are one quote. */
    private static List<String> parse(String line) {
        List<String> arguments = new ArrayList<>();
        int at = 0;
        while (line.startsWith(" \"", at)) {
            at += 2;
            StringBuilder argument = new StringBuilder();
            while (line.charAt(at) != '"' || line.charAt(at + 1) == '"') {
                argument.append(line.charAt(at));
                at += line.charAt(at) == '"' ? 2 : 1;
            }
            arguments.add(argument.toString());
            at++;
        }
        assertThat(line.substring(at)).isEqualTo(System.lineSeparator());
        return arguments;
    }

    private static byte[] randomImage(Random random) {
        byte[] result = new byte[0];
        for (int count = random.nextInt(6); count > 0; count--) {
            result = concat(result, FRAGMENTS.get(random.nextInt(FRAGMENTS.size())));
        }
        byte[] tail = new byte[random.nextInt(8) == 0 ? random.nextInt(400) : random.nextInt(12)];
        random.nextBytes(tail);
        result = concat(result, tail);
        if (result.length > 0 && random.nextInt(3) == 0) {
            result[random.nextInt(result.length)] = (byte) random.nextInt();
        }
        return result;
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }
}
