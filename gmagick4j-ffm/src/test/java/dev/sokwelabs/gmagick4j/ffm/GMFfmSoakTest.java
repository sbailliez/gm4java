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
package dev.sokwelabs.gmagick4j.ffm;

import dev.sokwelabs.gmagick4j.client.ImageFormat;
import dev.sokwelabs.gmagick4j.client.ImageMetadata;
import dev.sokwelabs.gmagick4j.ffm.enums.FilterType;
import dev.sokwelabs.gmagick4j.ffm.wand.DrawingWand;
import dev.sokwelabs.gmagick4j.ffm.wand.MagickWand;
import dev.sokwelabs.gmagick4j.ffm.wand.PixelWand;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.OptionalLong;
import java.util.function.IntConsumer;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("soak")
class GMFfmSoakTest {
    private static final int WARMUP_ITERATIONS = 100;
    /** Sufficient to go over the limit if each call keeps one {@code Image}. */
    private static final int PING_ITERATIONS = 100_000;
    private static final int SOAK_ITERATIONS = 2_500;
    private static final long MAX_RSS_GROWTH_BYTES = 128L * 1024L * 1024L;
    private static final byte[] PROFILE_BYTES = "soak-profile".getBytes(StandardCharsets.UTF_8);

    @Test
    void runsThousandsOfBlobRoundTripsWithoutNativeMemoryLeak() {
        NativeTestSupport.requireOrAssumeNative();
        byte[] source = MagickWandIntegrationTest.createPngBytes(160, 120, new Color(30, 90, 150));

        assertNoNativeMemoryGrowth(i -> assertThat(runOne(source, i)).isNotEmpty(), SOAK_ITERATIONS);
    }

    @Test
    void readsManyHeadersWithoutNativeMemoryLeak() {
        NativeTestSupport.requireOrAssumeNative();
        byte[] jpeg = HeaderReadTest.withSegment(
                MagickWandIntegrationTest.createJpegBytes(64, 64, new Color(30, 90, 150)), 0xE1, HeaderReadTest.exif(6));
        ImageMetadata expected = GMFfm.run(session -> session.readBytes(jpeg).identifyMetadata());

        assertNoNativeMemoryGrowth(i -> assertThat(BlobPing.ping(jpeg, ImageFormat.JPEG)).contains(expected), PING_ITERATIONS);
    }

    private static void assertNoNativeMemoryGrowth(IntConsumer action, int iterations) {
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            action.accept(i);
        }
        OptionalLong beforeRss = readSelfRssBytes();
        for (int i = 0; i < iterations; i++) {
            action.accept(i);
        }
        assertThat(GMFfm.activeSessionCount()).isEqualTo(0);

        OptionalLong afterRss = readSelfRssBytes();
        if (beforeRss.isPresent() && afterRss.isPresent()) {
            long growth = afterRss.getAsLong() - beforeRss.getAsLong();
            assertThat(growth)
                    .as("Native RSS growth after %d iterations (before=%d, after=%d)",
                            iterations, beforeRss.getAsLong(), afterRss.getAsLong())
                    .isLessThan(MAX_RSS_GROWTH_BYTES);
        }
    }

    private static byte[] runOne(byte[] source, int iteration) {
        return GMFfm.run(session -> {
            MagickWand root = session.readBytes(source);
            if (iteration % 25 == 0) {
                PixelWand pixel = session.newPixelWand("#336699");
                DrawingWand draw = session.newDrawingWand()
                        .setFillColor(pixel)
                        .rectangle(2, 2, 20, 20);
                root.draw(draw).setProfile("APP1", PROFILE_BYTES).getProfile("APP1");
                root.removeProfile("APP1");
            }
            return root.cloneWand()
                    .resize(64, 48, FilterType.LANCZOS, 1.0)
                    .strip()
                    .writeBytes("JPEG");
        });
    }

    private static OptionalLong readSelfRssBytes() {
        Path procStatus = Path.of("/proc/self/status");
        if (Files.isReadable(procStatus)) {
            try {
                for (String line : Files.readAllLines(procStatus, StandardCharsets.UTF_8)) {
                    if (line.startsWith("VmRSS:")) {
                        String digits = line.replaceAll("[^0-9]", "");
                        if (!digits.isEmpty()) {
                            return OptionalLong.of(Long.parseLong(digits) * 1024L);
                        }
                    }
                }
            } catch (IOException ignored) {
                return OptionalLong.empty();
            }
        }
        return OptionalLong.empty();
    }
}
