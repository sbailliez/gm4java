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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Integration tests exercising {@link GMClient} against a real GraphicsMagick ({@code gm}) binary.
 */
@EnabledIf("isGraphicsMagickAvailable")
class GMClientIntegrationTest {

    @TempDir
    Path tempDir;

    static boolean isGraphicsMagickAvailable() {
        String gm = GMClient.findExecutable().map(Path::toString).orElse("gm");
        try {
            Process process = new ProcessBuilder(gm, "version")
                    .redirectErrorStream(true)
                    .start();
            try {
                boolean finished = process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                return finished && process.exitValue() == 0;
            } finally {
                process.destroyForcibly();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private Path copySampleImage() throws IOException {
        Path target = tempDir.resolve("sample.png");
        try (InputStream in = getClass().getResourceAsStream("/a.png")) {
            assertThat(in).isNotNull();
            Files.copy(in, target);
        }
        return target;
    }

    @Test
    void identify_transform_pipeline_andStreaming_workEndToEnd() throws Exception {
        Path sample = copySampleImage();
        byte[] sampleBytes = Files.readAllBytes(sample);
        Path singleOut = tempDir.resolve("single.jpg");
        Path pipeLarge = tempDir.resolve("large.jpg");
        Path pipeMed = tempDir.resolve("med.png");
        Path pipeThumb = tempDir.resolve("thumb.gif");
        Path fakeSvg = tempDir.resolve("disguised.jpg");
        Files.writeString(fakeSvg, "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>");

        List<ClientExecutionListener.ExecutionEvent> events =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        GMClientConfig config = GMClientConfig.builder()
                .fastLaneWorkers(2)
                .slowLaneWorkers(2)
                .maxWorkerRssBytes(512L * 1024L * 1024L)
                .memoryLimit("128MiB")
                .executionListener(events::add)
                .build();

        try (GMClient client = GMClient.create(config)) {
            assertThat(client.graphicsMagickVersion()).matches("\\d+\\.\\d+\\.\\d+");
            assertThat(client.executablePath()).isNotBlank();
            assertThat(client.isHealthy()).isTrue();

            // Typed metadata via fast lane (Path) and streaming pipes (bytes & InputStream)
            ImageMetadata pathMeta = client.identify(sample).orElseThrow();
            assertThat(pathMeta.width()).isEqualTo(300);
            assertThat(pathMeta.height()).isEqualTo(500);
            assertThat(pathMeta.format()).isEqualTo(ImageFormat.PNG);
            assertThat(pathMeta.frames()).isEqualTo(1);
            assertThat(pathMeta.isAnimated()).isFalse();

            ImageMetadata byteMeta = client.identify(sampleBytes).orElseThrow();
            assertThat(byteMeta.width()).isEqualTo(300);
            assertThat(byteMeta.height()).isEqualTo(500);

            // Disguised SVG rejected before invoking GraphicsMagick
            assertThat(client.identify(fakeSvg)).isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.transform(fakeSvg, singleOut, GMRecipe.builder().resize(50, 50).build()))
                    .isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.identify("<svg/>".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .isInstanceOf(GMResult.InvalidImage.class);

            // Immutable reusable recipe (Path -> Path)
            GMRecipe jpegThumb = GMRecipe.builder()
                    .autoOrient()
                    .strip()
                    .resize(120, 120)
                    .quality(85)
                    .outputFormat(ImageFormat.JPEG)
                    .build();
            assertThat(client.transform(sample, singleOut, jpegThumb).orElseThrow()).isEqualTo(singleOut);
            ImageMetadata singleMeta = client.identify(singleOut).orElseThrow();
            assertThat(singleMeta.format()).isEqualTo(ImageFormat.JPEG);
            assertThat(singleMeta.width()).isEqualTo(72);
            assertThat(singleMeta.height()).isEqualTo(120);

            // Zero-temp-file streaming transform (bytes -> bytes and InputStream -> OutputStream)
            byte[] jpegBytes = client.transform(sampleBytes, jpegThumb).orElseThrow();
            assertThat(ImageSniffer.sniff(jpegBytes)).isEqualTo(ImageFormat.JPEG);
            assertThat(client.identify(jpegBytes).orElseThrow().height()).isEqualTo(120);

            ByteArrayOutputStream streamedOut = new ByteArrayOutputStream();
            long written = client.transform(new ByteArrayInputStream(sampleBytes), streamedOut, jpegThumb)
                    .orElseThrow();
            assertThat(written).isEqualTo(streamedOut.size()).isPositive();
            assertThat(ImageSniffer.sniff(streamedOut.toByteArray())).isEqualTo(ImageFormat.JPEG);

            // Single-decode multi-output fan-out pipeline
            GMPipeline pipeline = GMPipeline.from(singleOut)
                    .autoOrient()
                    .strip()
                    .resize(60, 100)
                    .write(ImageFormat.JPEG, pipeLarge)
                    .resize(30, 50)
                    .write(ImageFormat.PNG, pipeMed)
                    .resize(15, 25)
                    .write(ImageFormat.GIF, pipeThumb)
                    .build();
            List<Path> outputs = client.execute(pipeline).orElseThrow();
            assertThat(outputs).containsExactly(pipeLarge, pipeMed, pipeThumb);
            assertThat(client.identify(pipeLarge).orElseThrow().height()).isEqualTo(100);
            assertThat(client.identify(pipeMed).orElseThrow().height()).isEqualTo(50);
            assertThat(client.identify(pipeThumb).orElseThrow().height()).isEqualTo(25);

            // Fluent client-bound pipeline shortcut
            Path fluentOut1 = tempDir.resolve("fluent1.jpg");
            Path fluentOut2 = tempDir.resolve("fluent2.png");
            List<Path> fluentOutputs = client.pipeline(singleOut)
                    .resize(40, 60).write(ImageFormat.JPEG, fluentOut1)
                    .resize(20, 30).write(ImageFormat.PNG, fluentOut2)
                    .execute()
                    .orElseThrow();
            assertThat(fluentOutputs).containsExactly(fluentOut1, fluentOut2);
            assertThat(fluentOut1).exists();
            assertThat(fluentOut2).exists();

            // Real JPEG with EXIF Orientation=6 (RightTop) swaps orientedWidth/orientedHeight
            Path exifJpeg = writeExifRotatedJpeg(singleOut, tempDir.resolve("exif6.jpg"));
            ImageMetadata exifMeta = client.identify(exifJpeg).orElseThrow();
            assertThat(exifMeta.orientation()).isEqualTo(ImageOrientation.RIGHT_TOP);
            assertThat(exifMeta.orientedWidth()).isEqualTo(exifMeta.height());
            assertThat(exifMeta.orientedHeight()).isEqualTo(exifMeta.width());

            // Execution listener captured FAST, SLOW, and STREAMING lanes
            assertThat(events).extracting(ClientExecutionListener.ExecutionEvent::lane)
                    .contains(
                            ClientExecutionListener.Lane.FAST,
                            ClientExecutionListener.Lane.SLOW,
                            ClientExecutionListener.Lane.STREAMING);

            // Throwing listener never disrupts execution
            try (GMClient noisy = GMClient.create(GMClientConfig.builder()
                    .executionListener(event -> {
                        throw new IllegalStateException("listener boom");
                    })
                    .build())) {
                assertThat(noisy.identify(sample).orElseThrow().width()).isEqualTo(300);
            }

            // Raw fast/slow lanes and timeout handling
            assertThat(client.executeFast(List.of("identify", "-format", "FAST", "xc:white"), Duration.ofSeconds(5))
                    .orElseThrow()).isEqualTo("FAST");
            assertThat(client.executeSlow(
                    List.of("convert", "-size", "1200x1200", "plasma:fractal", "-blur", "0x15", "null:"),
                    Duration.ofMillis(80)))
                    .isInstanceOf(GMResult.TimedOut.class);

            ClientStats stats = client.stats();
            assertThat(stats.workersCreated()).isPositive();
            assertThat(stats.streamingExecutions()).isGreaterThanOrEqualTo(4L);
            assertThat(stats.workersDestroyedOnError()).isPositive();

            // Missing file paths map to InvalidImage
            Path missing = tempDir.resolve("missing.png");
            assertThat(client.identify(missing)).isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.transform(missing, singleOut, jpegThumb)).isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.execute(pipeline = GMPipeline.from(missing).write(singleOut).build()))
                    .isInstanceOf(GMResult.InvalidImage.class);

            // Streaming transform without explicit outputFormat keeps sniffed input format
            GMRecipe noFormat = GMRecipe.builder().resize(40, 40).build();
            byte[] pngOut = client.transform(sampleBytes, noFormat).orElseThrow();
            assertThat(ImageSniffer.sniff(pngOut)).isEqualTo(ImageFormat.PNG);

            // Output limit exceeded on batch worker returns ResourceLimitExceeded
            GMClientConfig tinyBatch = GMClientConfig.builder()
                    .fastLaneWorkers(1)
                    .maxOutputChars(16)
                    .build();
            try (GMClient limited = GMClient.create(tinyBatch)) {
                assertThat(limited.executeFast(List.of("identify", "-verbose", sample.toString()),
                        Duration.ofSeconds(5)))
                        .isInstanceOf(GMResult.ResourceLimitExceeded.class);
            }

            // Streaming timeout, output limit, and corrupt input classification
            StreamingExecutor streamExec = new StreamingExecutor(client.executablePath(), config.environment(), 32L);
            assertThat(streamExec.executeToBytes(
                    List.of("convert", "png:-", "png:-"),
                    new ByteArrayInputStream(sampleBytes),
                    Duration.ofSeconds(5)))
                    .isInstanceOf(GMResult.ResourceLimitExceeded.class);
            assertThat(streamExec.executeToBytes(
                    List.of("convert", "-size", "1200x1200", "plasma:fractal", "-blur", "0x15", "null:"),
                    new ByteArrayInputStream(new byte[0]),
                    Duration.ofMillis(80)))
                    .isInstanceOf(GMResult.TimedOut.class);
            assertThat(streamExec.executeToBytes(
                    List.of("identify", "-"),
                    new ByteArrayInputStream("not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    Duration.ofSeconds(5)))
                    .isInstanceOf(GMResult.InvalidImage.class);

            StreamingExecutor badBin = new StreamingExecutor("/does/not/exist/gm", config.environment(), 1024L);
            assertThat(badBin.executeToBytes(
                    List.of("version"), new ByteArrayInputStream(new byte[0]), Duration.ofSeconds(2)))
                    .isInstanceOf(GMResult.Failed.class);

            // Default factory create() works and explicit missing path fails fast
            try (GMClient defaultClient = GMClient.create()) {
                assertThat(defaultClient.graphicsMagickVersion()).matches("\\d+\\.\\d+\\.\\d+");
            }
            org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                    GMClient.create(GMClientConfig.builder().gmPath("/does/not/exist/gm").build()))
                    .isInstanceOf(IllegalStateException.class);
        }

        // With sniffInputs=false, GM handles missing/corrupt input and classifies errors
        GMClientConfig noSniffCfg = GMClientConfig.builder()
                .fastLaneWorkers(1)
                .slowLaneWorkers(1)
                .sniffInputs(false)
                .build();
        try (GMClient noSniff = GMClient.create(noSniffCfg)) {
            assertThat(noSniff.executeFast(List.of("notacommand"), Duration.ofSeconds(5)))
                    .isInstanceOf(GMResult.Failed.class);
            assertThat(noSniff.identify(tempDir.resolve("missing2.png")))
                    .isInstanceOf(GMResult.InvalidImage.class);
            assertThat(noSniff.identify(new ByteArrayInputStream("bad".getBytes(
                    java.nio.charset.StandardCharsets.UTF_8))))
                    .isInstanceOf(GMResult.InvalidImage.class);
            assertThat(noSniff.transform(
                    "bad".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    GMRecipe.builder().resize(10, 10).build()))
                    .isInstanceOf(GMResult.InvalidImage.class);
            assertThat(noSniff.transform(
                    new ByteArrayInputStream("bad".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    new ByteArrayOutputStream(),
                    GMRecipe.builder().resize(10, 10).build()))
                    .isInstanceOf(GMResult.InvalidImage.class);
            assertThat(noSniff.executeFast(List.of("convert", "x".repeat(4200)), Duration.ofSeconds(5)))
                    .isInstanceOf(GMResult.Failed.class);
            assertThat(noSniff.executeFast(
                    List.of("identify", "-format", "L1\nL2\nL3", "xc:white"), Duration.ofSeconds(5)).orElseThrow()
                    .lines().toList())
                    .containsExactly("L1", "L2", "L3");
            // Multi-frame animated GIF reports true frame count on BOTH Path and byte[]
            Path animGif = tempDir.resolve("anim.gif");
            noSniff.executeSlow(
                    List.of("convert", "-size", "20x10", "xc:red", "-size", "20x10", "xc:blue", animGif.toString()),
                    Duration.ofSeconds(5)).orElseThrow();
            ImageMetadata animPathMeta = noSniff.identify(animGif).orElseThrow();
            assertThat(animPathMeta.format()).isEqualTo(ImageFormat.GIF);
            assertThat(animPathMeta.frames()).isEqualTo(2);
            assertThat(animPathMeta.isAnimated()).isTrue();
            ImageMetadata animByteMeta = noSniff.identify(Files.readAllBytes(animGif)).orElseThrow();
            assertThat(animByteMeta.frames()).isEqualTo(2);
            assertThat(animByteMeta.isAnimated()).isTrue();

            // Streaming executor does not hang joining stdin pumper on blocking InputStream timeout
            java.io.InputStream blockingInput = new java.io.InputStream() {
                @Override
                public int read() throws IOException {
                    try {
                        Thread.sleep(10_000);
                        return -1;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IOException("interrupted", e);
                    }
                }
            };
            long startNanos = System.nanoTime();
            GMResult<byte[]> blockedRes = new StreamingExecutor(noSniff.executablePath(), config.environment(), 1024L)
                    .executeToBytes(List.of("identify", "-"), blockingInput, Duration.ofMillis(80));
            assertThat(blockedRes).isInstanceOf(GMResult.TimedOut.class);
            assertThat(java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos))
                    .isLessThan(2000L);

            assertThat(noSniff.executeFast(
                    List.of("identify", "-format", "a\"b", "xc:white"), Duration.ofSeconds(5)).orElseThrow())
                    .isEqualTo("a\"b");
        }
    }

    private static Path writeExifRotatedJpeg(Path sourceJpeg, Path targetJpeg) throws IOException {
        byte[] raw = Files.readAllBytes(sourceJpeg);
        // Minimal little-endian TIFF EXIF header with tag 0x0112 (Orientation) = 6 (RightTop)
        java.nio.ByteBuffer exif = java.nio.ByteBuffer.allocate(36).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        exif.put(new byte[] { 'E', 'x', 'i', 'f', 0, 0, 'I', 'I' });
        exif.putShort((short) 42);
        exif.putInt(8);
        exif.putShort((short) 1);
        exif.putShort((short) 0x0112);
        exif.putShort((short) 3);
        exif.putInt(1);
        exif.putInt(6);
        exif.putInt(0);
        byte[] payload = exif.array();
        int app1Len = payload.length + 2;
        byte[] out = new byte[raw.length + 2 + app1Len];
        out[0] = raw[0];
        out[1] = raw[1];
        out[2] = (byte) 0xFF;
        out[3] = (byte) 0xE1;
        out[4] = (byte) ((app1Len >>> 8) & 0xFF);
        out[5] = (byte) (app1Len & 0xFF);
        System.arraycopy(payload, 0, out, 6, payload.length);
        System.arraycopy(raw, 2, out, 6 + payload.length, raw.length - 2);
        Files.write(targetJpeg, out);
        return targetJpeg;
    }
}
