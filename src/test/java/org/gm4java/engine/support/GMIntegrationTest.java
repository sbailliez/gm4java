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
package org.gm4java.engine.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.gm4java.engine.GMException;
import org.gm4java.im4java.GMBatchCommand;
import org.gm4java.im4java.GMOperation;
import org.gm4java.im4java.GMOperation.GeometryAnnotation;
import org.im4java.core.IMOperation;
import org.im4java.process.ArrayListOutputConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Integration tests exercising gm4java against a real GraphicsMagick ({@code gm}) binary when available on {@code PATH}.
 */
@EnabledIf("isGraphicsMagickAvailable")
class GMIntegrationTest {

    @TempDir
    Path tempDir;

    static boolean isGraphicsMagickAvailable() {
        try {
            Process process = new ProcessBuilder("gm", "version")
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
            String identity = service.execute("identify", "-ping", "-format", "%w\n%h\n%m", input.toString());
            assertThat(identity.lines().toList()).containsExactly("300", "500", "PNG");

            service.execute("convert", input.toString(), "-resize", "100x100", output.toString());
            assertThat(output).exists();

            String resizedIdentity = service.execute("identify", "-ping", "-format", "%w %h", output.toString());
            assertThat(resizedIdentity).isEqualTo("60 100");
        }
    }

    @Test
    void pooledGMService_preservesQuotedArgumentsWithTrailingText() throws Exception {
        Path input = copySampleImage();
        Path output = tempDir.resolve("commented.miff");
        String comment = "hello \"gm4java\" world!";

        GMConnectionPoolConfig config = new GMConnectionPoolConfig();
        config.setMaxActive(2);
        config.setTestOnGet(true);
        PooledGMService service = new PooledGMService(config);
        try (service) {
            service.execute("convert", input.toString(), "-comment", comment, output.toString());
            String actual = service.execute("identify", "-format", "%c", output.toString());
            assertThat(actual).isEqualTo(comment);
            assertThat(service.getNumActive()).isZero();
            assertThat(service.getNumIdle()).isEqualTo(1);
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

            // Connection remains healthy after GM/IO errors
            String ok = service.execute("identify", "-ping", "-format", "%m", input.toString());
            assertThat(ok).isEqualTo("PNG");
        }
    }

    @Test
    void pooledGMService_supportsConcurrentExecutionAndEviction() throws Exception {
        Path input = copySampleImage();
        GMConnectionPoolConfig config = new GMConnectionPoolConfig();
        config.setMaxActive(4);
        config.setEvictAfterNumberOfUse(3);
        config.setTestOnGet(true);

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
}
