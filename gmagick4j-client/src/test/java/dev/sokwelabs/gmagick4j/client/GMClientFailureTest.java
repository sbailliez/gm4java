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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Failures of {@link GMClient} and {@link StreamingExecutor} that a real {@code gm} does not give on request. */
class GMClientFailureTest {

    private static final Duration LONG = Duration.ofSeconds(20);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] AVIF = "\0\0\0\0ftypavif".getBytes(StandardCharsets.US_ASCII);
    private static final GMRecipe RECIPE = GMRecipe.builder().resize(10, 10).build();

    @TempDir
    Path tempDir;

    @Test
    void readsTheVersionBehindOtherOutput() throws Exception {
        Path gm = FakeGm.create(tempDir, "echo warning; " + FakeGm.VERSION);
        try (GMClient client = GMClient.create(config(gm).build())) {
            assertThat(client.graphicsMagickVersion()).isEqualTo("1.3.50");
        }
    }

    @Test
    void refusesAProgramThatIsNotGraphicsMagick() throws Exception {
        Path gm = FakeGm.create(tempDir, "echo ImageMagick 7");
        assertThatThrownBy(() -> GMClient.create(config(gm).build()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unexpected output");
    }

    @Test
    @Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aVersionCommandThatHangsTimesOut() throws Exception {
        Path gm = FakeGm.create(tempDir, "exec sleep 30");
        assertThatThrownBy(() -> GMClient.create(config(gm).build()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Timed out");
    }

    @Test
    void anInterruptStopsTheVersionCommand() throws Exception {
        Path gm = FakeGm.create(tempDir, "exec >&-; exec sleep 30");
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> GMClient.create(config(gm).build()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Interrupted");
        } finally {
            assertThat(Thread.interrupted()).isTrue();
        }
    }

    @Test
    void aBrokenInputStreamIsAnInvalidImage() throws Exception {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("connection reset");
            }
        };
        try (GMClient client = GMClient.create(config(FakeGm.create(tempDir)).build())) {
            assertThat(client.identify(broken)).isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.transform(broken, new ByteArrayOutputStream(), RECIPE))
                    .isInstanceOf(GMResult.InvalidImage.class);
        }
    }

    @Test
    void anUnsafeInputIsRefusedByEachMethod() throws Exception {
        byte[] svg = "<svg/>".getBytes(StandardCharsets.US_ASCII);
        Path file = Files.write(tempDir.resolve("a.svg"), svg);
        try (GMClient client = GMClient.create(config(FakeGm.create(tempDir)).build())) {
            assertThat(client.transform(svg, RECIPE)).isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.transform(new ByteArrayInputStream(svg), new ByteArrayOutputStream(), RECIPE))
                    .isInstanceOf(GMResult.InvalidImage.class);
            assertThat(client.execute(GMPipeline.from(file).write(tempDir.resolve("b.png")).build()))
                    .isInstanceOf(GMResult.InvalidImage.class);
        }
    }

    @ParameterizedTest
    @CsvSource({
            "die, Failed",
            "hang, TimedOut",
            "long, ResourceLimitExceeded"
    })
    void eachBatchFailureReachesTheCaller(String command, String expected) throws Exception {
        Path png = Files.write(tempDir.resolve("a.png"), PNG);
        // The worker sees "identify" and "convert", so these names select the failure
        Path gm = FakeGm.create(tempDir);
        Files.writeString(gm, Files.readString(gm)
                .replace("              " + command + ")", "              identify|convert)")
                .replace("  " + command + ")", "  identify|convert)")
                .replace("\"$value\" /dev/zero", "1000 /dev/zero"));
        GMClientConfig config = config(gm).maxOutputChars(100)
                .fastLaneTimeout(Duration.ofSeconds(1)).slowLaneTimeout(Duration.ofSeconds(1)).build();
        try (GMClient client = GMClient.create(config)) {
            assertThat(List.of(client.identify(png), client.transform(png, tempDir.resolve("b.png"), RECIPE)))
                    .extracting(result -> result.getClass().getSimpleName())
                    .containsOnly(expected);
        }
    }

    @Test
    void aMissingTemporaryDirectoryFails() throws Exception {
        GMClientConfig config = config(FakeGm.create(tempDir)).tempDirectory(tempDir.resolve("missing")).build();
        try (GMClient client = GMClient.create(config)) {
            assertThat(client.identify(AVIF)).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                    assertThat(failed.message()).contains("temporary file"));
        }
    }

    @Test
    void anInterruptStopsTheCopyToTheTemporaryFile() throws Exception {
        try (GMClient client = GMClient.create(config(FakeGm.create(tempDir)).tempDirectory(tempDir).build())) {
            Thread.currentThread().interrupt();
            GMResult<ImageMetadata> result = client.identify(AVIF);
            assertThat(Thread.interrupted()).isTrue();
            assertThat(result).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                    assertThat(failed.message()).contains("Interrupted"));
        }
        try (var files = Files.list(tempDir)) {
            assertThat(files).noneMatch(file -> file.getFileName().toString().startsWith("gmagick4j-"));
        }
    }

    @Test
    void streamsTheBytesOfTheProcess() throws Exception {
        assertThat(stream(1024, "cat").orElseThrow()).isEqualTo(PNG);
        assertThat(stream(PNG.length, "cat").orElseThrow()).isEqualTo(PNG);
        assertThat(stream(PNG.length - 1, "cat")).isInstanceOf(GMResult.ResourceLimitExceeded.class);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Unable to open file         | InvalidImage",
            "Unable to read file         | InvalidImage",
            "Corrupt image               | InvalidImage",
            "No decode delegate          | InvalidImage",
            "Not a JPEG file             | InvalidImage",
            "Unexpected end-of-file      | InvalidImage",
            "Memory allocation failed    | ResourceLimitExceeded",
            "Pixel limit exceeded        | ResourceLimitExceeded",
            "Unrecognized option         | Failed"
    })
    void classifiesEachStreamingError(String message, String expected) throws Exception {
        assertThat(stream(1024, "stderr", message))
                .extracting(result -> result.getClass().getSimpleName()).isEqualTo(expected);
    }

    @Test
    void aStreamingFailureWithoutAMessageGivesTheExitCode() throws Exception {
        assertThat(streaming(1024).executeToBytes(List.of("exit"), InputStream.nullInputStream(), LONG))
                .isEqualTo(new GMResult.Failed<>("GraphicsMagick exited with code 3", null));
    }

    @Test
    void aProcessThatRefusesItsInputGivesTheCause() throws Exception {
        GMResult<byte[]> result = streaming(1024).executeToBytes(
                List.of("refuse-input"), new ByteArrayInputStream(new byte[1_000_000]), LONG);
        assertThat(result).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                assertThat(failed.cause()).isInstanceOf(IOException.class));
    }

    @Test
    void aLongErrorTextIsCut() throws Exception {
        assertThat(stream(1024, "flood-stderr")).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                assertThat(failed.message()).hasSize(16_384));
    }

    @Test
    void aBrokenOutputStreamFails() throws Exception {
        OutputStream broken = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("client went away");
            }
        };
        assertThat(streaming(1024).executeToStream(List.of("cat"), new ByteArrayInputStream(PNG), broken, LONG))
                .isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                        assertThat(failed.message()).contains("client went away"));
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.SECONDS)
    void anInterruptStopsTheStreamingProcess() throws Exception {
        StreamingExecutor executor = streaming(1024);
        Thread.currentThread().interrupt();
        GMResult<byte[]> result = executor.executeToBytes(
                List.of("close-output"), InputStream.nullInputStream(), Duration.ZERO);
        assertThat(Thread.interrupted()).isTrue();
        assertThat(result).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                assertThat(failed.message()).contains("Interrupted"));
    }

    private GMResult<byte[]> stream(long maxOutputBytes, String... command) throws IOException {
        return streaming(maxOutputBytes).executeToBytes(List.of(command), new ByteArrayInputStream(PNG), LONG);
    }

    private StreamingExecutor streaming(long maxOutputBytes) throws IOException {
        return new StreamingExecutor(FakeGm.create(tempDir).toString(), Map.of(), maxOutputBytes);
    }

    private static GMClientConfig.Builder config(Path gm) {
        return GMClientConfig.builder().gmPath(gm).asyncReplacement(false);
    }
}
