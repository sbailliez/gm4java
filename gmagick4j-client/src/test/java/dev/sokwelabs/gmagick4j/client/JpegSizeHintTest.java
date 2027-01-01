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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
import java.util.concurrent.CountDownLatch;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;

/** The automatic size hint must never make the decoder enlarge a JPEG. */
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
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", out);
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

    private static GMRecipe recipe(int width, int height) {
        return GMRecipe.builder().resize(width, height, ">").outputFormat(ImageFormat.JPEG).build();
    }

    @ParameterizedTest
    @CsvSource({
            "300, 300, 400, 300",
            "200, 200, 400, 300",
            "200, 150, 400, 300",
            "100, 75, 200, 150",
            "150, 10, 400, 300"})
    void decodesAtTheSameSizeOrSmaller(int width, int height, int decodedWidth, int decodedHeight) throws Exception {
        // "<" changes only an image that is smaller than the target, so the output has the decoded size
        GMRecipe recipe = GMRecipe.builder()
                .resize(width, height, "<").outputFormat(ImageFormat.JPEG).build();
        Path file = Files.write(tempDir.resolve("in.jpg"), jpeg);
        Path out = tempDir.resolve("out.jpg");
        Path piped = tempDir.resolve("pipeline.jpg");
        ByteArrayOutputStream streamed = new ByteArrayOutputStream();
        try (GMClient client = GMClient.create()) {
            client.transform(file, out, recipe).orElseThrow();
            client.pipeline(file).resize(width, height, "<").write(ImageFormat.JPEG, piped).execute().orElseThrow();
            client.transform(new ByteArrayInputStream(jpeg), streamed, recipe).orElseThrow();
            for (byte[] result : List.of(
                    Files.readAllBytes(out), Files.readAllBytes(piped), streamed.toByteArray(),
                    client.transform(jpeg, recipe).orElseThrow(),
                    client.transform(withMetadata(jpeg, 3), recipe).orElseThrow())) {
                assertThat(JpegSize.read(new ByteArrayInputStream(result)))
                        .contains(new JpegSize(decodedWidth, decodedHeight));
            }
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
                    new ByteArrayOutputStream(), recipe(10, 10))).isInstanceOf(GMResult.InvalidImage.class);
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
