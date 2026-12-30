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
package io.github.sokwelabs.gmagick4j.engine.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.sokwelabs.gmagick4j.engine.GMCommand;
import io.github.sokwelabs.gmagick4j.engine.GMException;
import io.github.sokwelabs.gmagick4j.engine.GMService;
import io.github.sokwelabs.gmagick4j.im4java.GMBatchCommand;
import io.github.sokwelabs.gmagick4j.im4java.GMOperation;
import io.github.sokwelabs.gmagick4j.im4java.GMOperation.GeometryAnnotation;
import org.im4java.core.IMOperation;
import org.im4java.process.ArrayListOutputConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Integration tests exercising gmagick4j against a real GraphicsMagick ({@code gm}) binary when available on {@code PATH}.
 */
@EnabledIf("isGraphicsMagickAvailable")
class GMIntegrationTest {

    @TempDir
    Path tempDir;

    static boolean isGraphicsMagickAvailable() {
        String gm = GMService.findExecutable().map(Path::toString).orElse("gm");
        try {
            Process process = new ProcessBuilder(gm, "version")
                    .redirectErrorStream(true)
                    .start();
            try {
                boolean finished = process.waitFor(5, TimeUnit.SECONDS);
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
    void simpleGMService_identifiesAndResizesImage() throws Exception {
        Path input = copySampleImage();
        Path output = tempDir.resolve("resized.png");

        try (SimpleGMService service = new SimpleGMService()) {
            assertThat(service.getGraphicsMagickVersion()).matches("\\d+\\.\\d+\\.\\d+");
            String identity = service.execute("identify", "-ping", "-format", "%w\n%h\n%m", input.toString());
            assertThat(identity.lines().toList()).containsExactly("300", "500", "PNG");

            GMCommand.convert()
                    .sizeHint(100, 100)
                    .inputFirstFrame(input)
                    .resize(100, 100)
                    .output(output)
                    .execute(service);
            assertThat(output).exists();

            String resizedIdentity = GMCommand.identify()
                    .ping()
                    .format("%w %h")
                    .input(output)
                    .execute(service);
            assertThat(resizedIdentity).isEqualTo("60 100");
        }
    }

    @Test
    void pooledGMService_preservesQuotedArgumentsAndOkNgOutputWithoutDesync() throws Exception {
        Path input = copySampleImage();
        Path quoted = tempDir.resolve("commented.miff");
        Path okFile = tempDir.resolve("ok.miff");
        Path ngFile = tempDir.resolve("ng.miff");
        String comment = "hello \"gmagick4j\" world!";

        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(1)
                .minIdle(1)
                .testOnGet(true)
                .openMpThreads(1)
                .memoryLimit("128MiB")
                .maxOutputChars(65536)
                .commandTimeout(Duration.ofSeconds(10))
                .build();
        PooledGMService service = new PooledGMService(config);
        try (service) {
            service.preparePool();
            assertThat(service.isHealthy()).isTrue();
            assertThat(service.getGraphicsMagickVersion()).matches("\\d+\\.\\d+\\.\\d+");
            assertThat(service.getNumIdle()).isEqualTo(1);

            service.execute("convert", input.toString(), "-comment", comment, quoted.toString());
            assertThat(service.execute("identify", "-format", "%c", quoted.toString())).isEqualTo(comment);

            // Random per-process sentinels ensure literal "OK" and "NG" lines do not desync the batch stream
            service.execute("convert", input.toString(), "-comment", "OK", okFile.toString());
            service.execute("convert", input.toString(), "-comment", "NG", ngFile.toString());
            assertThat(service.execute("identify", "-format", "%c", okFile.toString())).isEqualTo("OK");
            assertThat(service.execute("identify", "-format", "%c", ngFile.toString())).isEqualTo("NG");
            assertThat(service.execute("identify", "-ping", "-format", "%w %h", input.toString()))
                    .isEqualTo("300 500");

            PoolStats stats = service.getPoolStats();
            assertThat(stats.numActive()).isZero();
            assertThat(stats.numIdle()).isEqualTo(1);
            assertThat(stats.borrowedCount()).isGreaterThanOrEqualTo(6);
        }
        assertThat(service.getNumIdle()).isZero();
    }

    @Test
    void pooledGMService_handlesErrorsAndRemainsUsable() throws Exception {
        Path input = copySampleImage();
        Path missing = tempDir.resolve("does-not-exist.png");

        GMConnectionPoolConfig config = new GMConnectionPoolConfig();
        config.setMaxActive(1);
        try (PooledGMService service = new PooledGMService(config)) {
            assertThatThrownBy(() -> service.execute("invalidcmd", "arg"))
                    .isInstanceOf(GMException.class);
            assertThatThrownBy(() -> service.execute("identify", missing.toString()))
                    .isInstanceOf(IOException.class);
            // Oversized command containing newline must be rejected before writing (prevents gm batch injection/desync)
            String oversizedWithNewline = "x".repeat(4100) + "\nidentify -format INJECTED " + input;
            assertThatThrownBy(() -> service.execute("convert", oversizedWithNewline))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("4096");
            // Multi-byte UTF-8 > 4096 bytes must also be rejected cleanly without poisoning the pool
            String multiByte = "中".repeat(1360);
            assertThatThrownBy(() -> service.execute("identify", "-format", multiByte, input.toString()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("UTF-8 bytes");
            assertThat(service.getPoolStats().destroyedCount()).isZero();

            // Connection remains healthy after GM/IO/validation errors
            String ok = service.execute("identify", "-ping", "-format", "%m", input.toString());
            assertThat(ok).isEqualTo("PNG");
        }
    }

    @Test
    void pooledGMService_supportsConcurrentExecutionAndEviction() throws Exception {
        Path input = copySampleImage();
        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(4)
                .evictAfterNumberOfUse(3)
                .testOnGet(true)
                .build();

        try (PooledGMService service = new PooledGMService(config);
                ExecutorService executor = Executors.newFixedThreadPool(4)) {
            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                tasks.add(() -> service.execute("identify", "-ping", "-format", "%w %h %m", input.toString()));
            }
            List<Future<String>> futures = executor.invokeAll(tasks);
            for (Future<String> future : futures) {
                assertThat(future.get(10, TimeUnit.SECONDS)).isEqualTo("300 500 PNG");
            }
        }
    }

    @Test
    void im4javaIntegration_executesBatchCommandWithGMOperation() throws Exception {
        Path input = copySampleImage();
        Path output = tempDir.resolve("im4java.png");

        try (PooledGMService service = new PooledGMService(new GMConnectionPoolConfig())) {
            GMOperation resize = new GMOperation()
                    .source(input, null, null)
                    .resize(150, 150, EnumSet.of(GeometryAnnotation.FitUsingAspectRatio))
                    .stripProfiles()
                    .addImage(output);
            new GMBatchCommand(service, "convert").run(resize);
            assertThat(output).exists();

            IMOperation identify = new IMOperation();
            identify.ping();
            identify.format("%w\n%h\n%m");
            identify.addImage(output.toString());

            GMBatchCommand identifyCmd = new GMBatchCommand(service, "identify");
            ArrayListOutputConsumer out = new ArrayListOutputConsumer();
            identifyCmd.setOutputConsumer(out);
            identifyCmd.run(identify);

            assertThat(out.getOutput()).containsExactly("90", "150", "PNG");
        }
    }

    @Test
    void pooledGMService_concurrentCloseAndExecute_doesNotCorruptOutputs() throws Exception {
        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(1)
                .build();
        try (PooledGMService service = new PooledGMService(config);
                ExecutorService executor = Executors.newFixedThreadPool(3)) {
            for (int i = 0; i < 10; i++) {
                io.github.sokwelabs.gmagick4j.engine.GMConnection conn = service.getConnection();
                Future<String> f1 = executor.submit(() -> conn.execute("version"));
                Future<?> f2 = executor.submit((Callable<Void>) () -> {
                    conn.close();
                    return null;
                });
                String tagged = service.execute("identify", "-format", "TAG_THREE", "xc:blue");
                assertThat(tagged).isEqualTo("TAG_THREE");
                try {
                    assertThat(f1.get(5, TimeUnit.SECONDS)).contains("GraphicsMagick");
                } catch (java.util.concurrent.ExecutionException e) {
                    assertThat(e.getCause())
                            .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMServiceException.class)
                            .hasMessageContaining("closed");
                }
                f2.get(5, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    void gmCommand_extendedWorkflowsAndPerCommandTimeout_workAgainstRealGM() throws Exception {
        Path input = copySampleImage();
        Path cropped = tempDir.resolve("cropped.out");
        Path padded = tempDir.resolve("padded.png");

        List<io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent> events =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(1)
                .openMpThreads(1)
                .commandTimeout(Duration.ofSeconds(10))
                .executionListener(events::add)
                .build();

        try (PooledGMService service = new PooledGMService(config)) {
            GMCommand.convert()
                    .input("png", input)
                    .autoOrient()
                    .strip()
                    .crop(120, 80, 10, 20)
                    .output("png", cropped)
                    .execute(service);
            assertThat(GMCommand.identify().ping().format("%w %h %m").input(cropped).execute(service))
                    .isEqualTo("120 80 PNG");

            GMCommand.convert()
                    .input(cropped)
                    .resize(60, 60)
                    .background("white")
                    .gravity("center")
                    .extent(100, 100)
                    .trim()
                    .borderColor("transparent")
                    .border(5, 5)
                    .output("png", padded)
                    .execute(service);
            assertThat(padded).exists();

            String trimInfo = GMCommand.convert()
                    .input(padded)
                    .format("%@")
                    .outputInfo()
                    .execute(service);
            assertThat(trimInfo).matches("\\d+x\\d+[+-]\\d+[+-]\\d+");

            assertThatThrownBy(() -> GMCommand.convert()
                    .arg("-size").arg("1200x1200")
                    .arg("plasma:fractal")
                    .arg("-blur").arg("0x15")
                    .arg("null:")
                    .timeout(Duration.ofMillis(80))
                    .execute(service))
                    .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMTimeoutException.class)
                    .satisfies(ex -> assertThat(((io.github.sokwelabs.gmagick4j.engine.GMTimeoutException) ex).getTimeout())
                            .isEqualTo(Duration.ofMillis(80)));

            assertThat(events).extracting(io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent::outcome)
                    .containsExactly(
                            io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                            io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                            io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                            io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                            io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.TIMEOUT);
        }
    }
}
