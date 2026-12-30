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
package io.github.sokwelabs.gmagick4j.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

/**
 * Runs HEIC and AVIF files, and the resource limits, through a real {@code gm}.
 * <p>
 * The fixtures {@code rotated.heic} and {@code rotated.avif} store 96x64 pixels, a rotation in the container, and EXIF
 * orientation 6. Upright, they are 64x96 with a green band at the top.
 */
@EnabledIf("io.github.sokwelabs.gmagick4j.client.GMClientIntegrationTest#isGraphicsMagickAvailable")
class GMClientHeifAndLimitsTest {

    private static final int UPRIGHT_WIDTH = 64;
    private static final int UPRIGHT_HEIGHT = 96;

    @TempDir
    Path tempDir;

    private Path spool;

    @BeforeEach
    void createSpoolDirectory() throws IOException {
        spool = Files.createDirectory(tempDir.resolve("spool"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rotated.avif", "rotated.heic"})
    void identifiesFromPathBytesAndStream(String name) throws Exception {
        try (GMClient client = client()) {
            Path file = decodableFixture(client, name);
            byte[] bytes = Files.readAllBytes(file);

            for (GMResult<ImageMetadata> result : List.of(
                    client.identify(file),
                    client.identify(bytes),
                    client.identify(new ByteArrayInputStream(bytes)))) {
                ImageMetadata meta = result.orElseThrow();
                assertThat(meta.orientedWidth()).isEqualTo(UPRIGHT_WIDTH);
                assertThat(meta.orientedHeight()).isEqualTo(UPRIGHT_HEIGHT);
            }
        }
        assertSpoolIsEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"rotated.avif", "rotated.heic"})
    void transformsAreUprightWithAndWithoutAutoOrient(String name) throws Exception {
        try (GMClient client = client()) {
            Path file = decodableFixture(client, name);
            byte[] bytes = Files.readAllBytes(file);

            for (GMRecipe recipe : List.of(
                    GMRecipe.builder().outputFormat(ImageFormat.JPEG).build(),
                    GMRecipe.builder().autoOrient().outputFormat(ImageFormat.JPEG).build())) {
                Path out = tempDir.resolve("out.jpg");
                client.transform(file, out, recipe).orElseThrow();
                assertUpright(client, out);

                assertUpright(client, write("bytes.jpg", client.transform(bytes, recipe).orElseThrow()));

                ByteArrayOutputStream streamed = new ByteArrayOutputStream();
                client.transform(new ByteArrayInputStream(bytes), streamed, recipe).orElseThrow();
                assertUpright(client, write("stream.jpg", streamed.toByteArray()));
            }

            Path first = tempDir.resolve("first.jpg");
            Path last = tempDir.resolve("last.jpg");
            client.pipeline(file).autoOrient()
                    .write(ImageFormat.JPEG, first)
                    .write(ImageFormat.JPEG, last)
                    .execute().orElseThrow();
            assertUpright(client, first);
            assertUpright(client, last);
        }
        assertSpoolIsEmpty();
    }

    @Test
    void spooledInputHonorsTheTimeoutAndReadErrors() throws Exception {
        byte[] header = fixture("rotated.avif");
        CountDownLatch release = new CountDownLatch(1);
        InputStream stalled = new TailInputStream(header, () -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                throw new IOException("interrupted", e);
            }
        });
        InputStream broken = new TailInputStream(header, () -> {
            throw new IOException("connection reset");
        });
        GMRecipe recipe = GMRecipe.builder()
                .outputFormat(ImageFormat.JPEG).timeout(Duration.ofMillis(200)).build();
        try (GMClient client = client()) {
            assertThat(client.transform(stalled, new ByteArrayOutputStream(), recipe))
                    .isInstanceOf(GMResult.TimedOut.class);
            assertThat(client.transform(broken, new ByteArrayOutputStream(), recipe))
                    .isInstanceOf(GMResult.InvalidImage.class);
        } finally {
            release.countDown();
        }
        assertSpoolIsEmpty();
    }

    /** The stream never ends and ignores the interrupt, so only the closed file can stop the copy. */
    @Test
    void copyStopsAfterTheTimeout() throws Exception {
        AtomicLong reads = new AtomicLong();
        InputStream head = new ByteArrayInputStream(fixture("rotated.avif"));
        InputStream endless = new InputStream() {
            @Override
            public int read() throws IOException {
                return Math.max(0, head.read());
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                reads.incrementAndGet();
                LockSupport.parkNanos(1_000_000L);
                int count = head.read(buffer, offset, length);
                return count < 0 ? 1 : count;
            }
        };
        GMRecipe recipe = GMRecipe.builder()
                .outputFormat(ImageFormat.JPEG).timeout(Duration.ofMillis(100)).build();
        try (GMClient client = client()) {
            assertThat(client.transform(endless, new ByteArrayOutputStream(), recipe))
                    .isInstanceOf(GMResult.TimedOut.class);
        }
        Thread.sleep(200);
        long afterTimeout = reads.get();
        Thread.sleep(200);
        assertThat(reads.get()).isEqualTo(afterTimeout);
        assertSpoolIsEmpty();
    }

    /** With a timeout this short, the file can be removed before the copy starts. It must not come back. */
    @Test
    void removedFileIsNotMadeAgain() throws Exception {
        byte[] avif = fixture("rotated.avif");
        GMRecipe recipe = GMRecipe.builder().outputFormat(ImageFormat.JPEG).timeout(Duration.ofNanos(1)).build();
        try (GMClient client = client()) {
            for (int i = 0; i < 200; i++) {
                assertThat(client.transform(avif, recipe)).isInstanceOf(GMResult.TimedOut.class);
            }
        }
        Thread.sleep(200);
        assertSpoolIsEmpty();
    }

    @Test
    void graphicsMagickReportsEachConfiguredLimit() {
        GMClientConfig config = GMClientConfig.builder()
                .memoryLimit("64M").mapLimit("65M").diskLimit("66M")
                .pixelsLimit("1000").widthLimit("101").heightLimit("102")
                .build();
        try (GMClient client = GMClient.create(config)) {
            String limits = client.executeFast(List.of("convert", "-list", "resource"), Duration.ofSeconds(5))
                    .orElseThrow();
            assertThat(limits)
                    .containsPattern("Memory:\\s+64\\.0Mi")
                    .containsPattern("Map:\\s+65\\.0Mi")
                    .containsPattern("Disk:\\s+66\\.0Mi")
                    .containsPattern("Pixels:\\s+1000")
                    .containsPattern("Width:\\s+101")
                    .containsPattern("Height:\\s+102");
        }
    }

    @Test
    void anImageAboveThePixelLimitIsRefused() throws Exception {
        Path png = write("a.png", fixture("a.png"));
        GMRecipe recipe = GMRecipe.builder().resize(10, 10).outputFormat(ImageFormat.JPEG).build();
        try (GMClient client = GMClient.create(GMClientConfig.builder().pixelsLimit("1000").build())) {
            assertThat(client.transform(png, tempDir.resolve("no.jpg"), recipe).isOk()).isFalse();
            assertThat(client.transform(Files.readAllBytes(png), recipe).isOk()).isFalse();
        }
    }

    private GMClient client() {
        return GMClient.create(GMClientConfig.builder().tempDirectory(spool).build());
    }

    /** Some builds of libheif have no HEVC decoder. */
    private Path decodableFixture(GMClient client, String name) throws IOException {
        Path file = write(name, fixture(name));
        boolean decodable = client.executeSlow(
                List.of("convert", "heif:" + file, "null:"), Duration.ofSeconds(10)).isOk();
        assumeTrue(decodable, "gm cannot decode " + name);
        return file;
    }

    private Path write(String name, byte[] bytes) throws IOException {
        return Files.write(tempDir.resolve(name), bytes);
    }

    private byte[] fixture(String name) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/" + name)) {
            assertThat(in).isNotNull();
            return in.readAllBytes();
        }
    }

    private void assertUpright(GMClient client, Path jpeg) throws IOException {
        ImageMetadata meta = client.identify(jpeg).orElseThrow();
        assertThat(meta.orientation()).isIn(ImageOrientation.TOP_LEFT, ImageOrientation.UNDEFINED);
        BufferedImage image = ImageIO.read(jpeg.toFile());
        assertThat(image.getWidth()).isEqualTo(UPRIGHT_WIDTH);
        assertThat(image.getHeight()).isEqualTo(UPRIGHT_HEIGHT);
        assertThat(isGreen(image.getRGB(UPRIGHT_WIDTH / 2, 4))).isTrue();
        assertThat(isGreen(image.getRGB(UPRIGHT_WIDTH / 2, UPRIGHT_HEIGHT - 4))).isFalse();
    }

    private static boolean isGreen(int rgb) {
        return (rgb >> 8 & 0xFF) > (rgb & 0xFF);
    }

    private void assertSpoolIsEmpty() throws IOException {
        try (Stream<Path> files = Files.list(spool)) {
            assertThat(files.map(Path::getFileName).map(Path::toString).filter(n -> n.startsWith("gmagick4j-")))
                    .isEmpty();
        }
    }

    private interface Tail {
        void read() throws IOException;
    }

    /** Gives some bytes, then does what the tail does. */
    private static final class TailInputStream extends InputStream {
        private final InputStream head;
        private final Tail tail;

        TailInputStream(byte[] head, Tail tail) {
            this.head = new ByteArrayInputStream(head);
            this.tail = tail;
        }

        @Override
        public int read() throws IOException {
            int value = head.read();
            if (value < 0) {
                tail.read();
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int count = head.read(buffer, offset, length);
            if (count < 0) {
                tail.read();
            }
            return count;
        }
    }
}
