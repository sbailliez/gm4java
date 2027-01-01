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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.function.UnaryOperator;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;

/** The automatic size hint must not change the result of a command, only its speed. */
class JpegSizeHintTest {
    private static final int SOF0 = 0xC0;

    @TempDir
    private Path tempDir;
    private byte[] jpeg = new byte[0];

    @BeforeEach
    void createJpeg() throws IOException {
        jpeg = jpeg(400, 300);
    }

    private static byte[] jpeg(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Waves with no symmetry, and a small texture that shows a reduced decode
                int wave = (int) (100 + 60 * Math.sin(x / 31.0) + 40 * Math.cos(y / 17.0)) + (x * 7 + y * 3) % 11;
                image.setRGB(x, y, new Color(wave, wave, wave).getRGB());
            }
        }
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    /** Adds metadata segments after the start marker, as a camera does. */
    private static byte[] withMetadata(byte[] source, int segments) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(source, 0, 2);
        for (int i = 0; i < segments; i++) {
            out.writeBytes(new byte[] {(byte) 0xFF, (byte) 0xEE, (byte) 0xFF, (byte) 0xFF});
            out.writeBytes(new byte[65_533]);
        }
        out.write(source, 2, source.length - 2);
        return out.toByteArray();
    }

    private static byte[] bytes(int... values) {
        byte[] out = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = (byte) values[i];
        }
        return out;
    }

    /** The output must have the size that it has without the hint, and almost the same pixels. */
    private void assertSameImage(byte[] source, UnaryOperator<GMRecipe.Builder> operations, boolean reduced)
            throws Exception {
        GMRecipe recipe = operations.apply(GMRecipe.builder()).outputFormat(ImageFormat.PNG).build();
        GMRecipe fullDecode = operations.apply(GMRecipe.builder())
                .autoSizeHint(false).outputFormat(ImageFormat.PNG).build();
        Path file = Files.write(tempDir.resolve("in.jpg"), source);
        Path out = tempDir.resolve("out.png");
        Path piped = tempDir.resolve("pipeline.png");
        ByteArrayOutputStream streamed = new ByteArrayOutputStream();
        try (GMClient client = GMClient.create()) {
            BufferedImage expected = decode(client.transform(source, fullDecode).orElseThrow());
            client.transform(file, out, recipe).orElseThrow();
            client.pipeline(file).apply(recipe).write(ImageFormat.PNG, piped).execute().orElseThrow();
            client.transform(new ByteArrayInputStream(source), streamed, recipe).orElseThrow();
            for (byte[] result : List.of(
                    Files.readAllBytes(out), Files.readAllBytes(piped), streamed.toByteArray(),
                    client.transform(source, recipe).orElseThrow(),
                    client.transform(withMetadata(source, 3), recipe).orElseThrow())) {
                BufferedImage actual = decode(result);
                assertThat(actual.getWidth()).isEqualTo(expected.getWidth());
                assertThat(actual.getHeight()).isEqualTo(expected.getHeight());
                double difference = meanDifference(expected, actual);
                // Without the hint the pixels are equal. A different scale or area is far above 8.
                assertThat(difference > 0).as("reduced decode").isEqualTo(reduced);
                assertThat(difference).isLessThan(8);
            }
        }
    }

    private static BufferedImage decode(byte[] image) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(image));
    }

    private static double meanDifference(BufferedImage first, BufferedImage second) {
        long sum = 0;
        for (int y = 0; y < first.getHeight(); y++) {
            for (int x = 0; x < first.getWidth(); x++) {
                sum += Math.abs(new Color(first.getRGB(x, y)).getRed() - new Color(second.getRGB(x, y)).getRed());
            }
        }
        return (double) sum / (first.getWidth() * first.getHeight());
    }

    private static byte[] withOrientation(byte[] source, int orientation) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(source, 0, 2);
        out.writeBytes(bytes(0xFF, 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'I', 'I', 0x2A, 0, 8, 0, 0, 0,
                1, 0, 0x12, 1, 3, 0, 1, 0, 0, 0, orientation, 0, 0, 0, 0, 0, 0, 0));
        out.write(source, 2, source.length - 2);
        return out.toByteArray();
    }

    @Test
    void reducesTheDecodeForEachTypeOfResize() throws Exception {
        assertSameImage(jpeg, b -> b.resize(100, 75), true);
        assertSameImage(jpeg, b -> b.option("-filter", "Lanczos").resize(100, 75), true);
        assertSameImage(jpeg, b -> b.resize(60, 60, "^"), true);
        assertSameImage(jpeg, b -> b.resize(60, 60, "!"), true);
        assertSameImage(jpeg, b -> b.resizeWidth(100), true);
        assertSameImage(jpeg, b -> b.resizeHeight(75), true);
        assertSameImage(jpeg, b -> b.strip().quality(80).thumbnail(50, 50).crop(20, 20, 5, 5), true);
    }

    @Test
    void decodesASmallImageAtFullSize() throws Exception {
        assertSameImage(jpeg, b -> b.resize(300, 300), false);
        assertSameImage(jpeg, b -> b.resizeWidth(300), false);
        assertSameImage(jpeg, b -> b.resizeHeight(600), false);
    }

    @Test
    void anOperationOnPixelsBeforeTheResizePreventsTheHint() throws Exception {
        assertSameImage(jpeg, b -> b.crop(100, 100, 200, 100).resize(30, 30), false);
        assertSameImage(jpeg, b -> b.crop(100, 100, 50, 0).resizeWidth(30), false);
        assertSameImage(jpeg, b -> b.border(20, 20).resize(50, 50), false);
        assertSameImage(jpeg, b -> b.gravity("center").extent(600, 600).resize(50, 50), false);
        assertSameImage(jpeg, b -> b.trim().resize(50, 50), false);
        assertSameImage(jpeg, b -> b.option("-rotate", "90").resizeWidth(50), false);
    }

    /** These use the size of the input, so a reduced decode gives a different output size. */
    @Test
    void aResizeRelativeToTheInputPreventsTheHint() throws Exception {
        assertSameImage(jpeg, b -> b.resize(50, 50, "%"), false);
        assertSameImage(jpeg, b -> b.resize(50, 50, "<"), false);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void autoOrientKeepsSufficientPixels(int orientation) throws Exception {
        byte[] panorama = withOrientation(jpeg(1600, 200), orientation);
        // The short side can become the width, so 1600x200 pixels are necessary for a width of 150
        assertSameImage(panorama, b -> b.autoOrient().resizeWidth(150), false);
        assertSameImage(panorama, b -> b.autoOrient().resizeWidth(40), true);
        assertSameImage(panorama, b -> b.autoOrient().resizeHeight(40), true);
        assertSameImage(panorama, b -> b.resizeHeight(40).autoOrient(), true);
    }

    @Test
    void anOutputBeforeTheResizeKeepsItsFullSize() throws Exception {
        Path file = Files.write(tempDir.resolve("in.jpg"), jpeg);
        Path full = tempDir.resolve("full.jpg");
        Path thumb = tempDir.resolve("thumb.jpg");
        try (GMClient client = GMClient.create()) {
            client.pipeline(file).write(ImageFormat.JPEG, full).resize(50, 50).write(ImageFormat.JPEG, thumb)
                    .execute().orElseThrow();
        }
        assertThat(JpegSize.read(full)).contains(new JpegSize(400, 300));
        assertThat(JpegSize.read(thumb)).contains(new JpegSize(50, 38));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "300x, 4000, 3000, 600x450",
            "x300, 4000, 3000, 800x600",
            "300x225, 4000, 3000, 600x450",
            "300x300, 4000, 3000, 800x600",
            "100x, 3000, 2001, 200x134",
            "100x75>, 400, 300, 200x150",
            "200x150, 400, 300, -",
            "300x!, 4000, 3000, -",
            "50%, 4000, 3000, -",
            "0x0, 4000, 3000, -",
            "300x, 4000, 0, -"})
    void calculatesTheHint(String geometry, int width, int height, @Nullable String expected) {
        assertThat(ShrinkHint.of(List.of("-resize", geometry))
                .flatMap(hint -> hint.argument(new JpegSize(width, height))))
                .isEqualTo(Optional.ofNullable(expected));
    }

    @Test
    void usesTheLargestTargetAndExaminesOnlyTheOperationsBeforeTheFirst() {
        JpegSize photo = new JpegSize(4000, 3000);
        assertThat(ShrinkHint.of(List.of("-resize", "200x", "-crop", "9x9+0+0", "-resize", "400x", "-resize", "50%"))
                .orElseThrow().argument(photo)).contains("800x600");
        assertThat(ShrinkHint.of(List.of("-auto-orient", "-resize", "300x")).orElseThrow().argument(photo))
                .contains("800x600");
        assertThat(ShrinkHint.of(List.of("-background", "-crop", "-resize", "300x"))).isPresent();
        for (List<String> operations : List.of(
                List.<String>of(), List.of("-strip"), List.of("-resize"), List.of("-write", "a.jpg", "-resize", "9x9"))) {
            assertThat(ShrinkHint.of(operations)).isEmpty();
        }
    }

    @Test
    void aStreamThatStopsInTheHeaderTimesOut() {
        CountDownLatch never = new CountDownLatch(1);
        InputStream stalled = new InputStream() {
            @Override
            public int read() throws IOException {
                try {
                    never.await();
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
                return -1;
            }
        };
        byte[] head = Arrays.copyOf(withMetadata(jpeg, 1), 1000);
        GMRecipe recipe = GMRecipe.builder().resize(10, 10).timeout(Duration.ofMillis(100)).build();
        try (GMClient client = GMClient.create()) {
            assertThat(client.transform(new SequenceInputStream(new ByteArrayInputStream(head), stalled),
                    new ByteArrayOutputStream(), recipe)).isInstanceOf(GMResult.TimedOut.class);
        }
    }

    @Test
    void aStreamThatFailsInTheHeaderIsAnInvalidImage() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("broken");
            }
        };
        byte[] head = Arrays.copyOf(withMetadata(jpeg, 1), 1000);
        try (GMClient client = GMClient.create()) {
            assertThat(client.transform(new SequenceInputStream(new ByteArrayInputStream(head), broken),
                    new ByteArrayOutputStream(), GMRecipe.builder().resize(10, 10).build())).isInstanceOf(GMResult.InvalidImage.class);
        }
    }

    @Test
    void readsTheSizeAfterTheMetadata() throws IOException {
        JpegSize expected = new JpegSize(400, 300);
        assertThat(JpegSize.read(new ByteArrayInputStream(jpeg))).contains(expected);
        assertThat(JpegSize.read(new ByteArrayInputStream(withMetadata(jpeg, 20)))).contains(expected);
        assertThat(JpegSize.read(new ByteArrayInputStream(withMetadata(jpeg, 129)))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {SOF0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC9, 0xCF})
    void readsEachTypeOfFrame(int marker) throws IOException {
        // A restart marker, a Huffman table of 1 byte, and fill bytes come first
        byte[] header = bytes(0xFF, 0xD8, 0xFF, 0xD0, 0xFF, 0xC4, 0, 3, 7, 0xFF, 0xFF, marker, 0, 17, 8, 1, 2, 3, 4);
        assertThat(JpegSize.read(new ByteArrayInputStream(header))).contains(new JpegSize(0x304, 0x102));
    }

    @Test
    void givesNoSizeForADamagedHeader() throws IOException {
        for (byte[] damaged : List.of(
                bytes(),
                bytes(0x89, 0x50, 0xFF, SOF0, 0, 17, 8, 1, 2, 3, 4),
                bytes(0xFF, 0xD8, 0xFF, SOF0, 0, 17, 8, 1),
                bytes(0xFF, 0xD8, 0xFF, 0xD9, 0xFF, SOF0, 0, 17, 8, 1, 2, 3, 4),
                bytes(0xFF, 0xD8, 0xFF, 0xDA, 0xFF, SOF0, 0, 17, 8, 1, 2, 3, 4),
                bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 1, 0xFF, SOF0, 0, 17, 8, 1, 2, 3, 4),
                bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 50, 1))) {
            assertThat(JpegSize.read(new ByteArrayInputStream(damaged))).isEmpty();
        }
    }
}
