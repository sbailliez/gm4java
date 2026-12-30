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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Drives a {@link BatchWorker} against a {@code gm} that stops, hangs, or writes too much. */
class BatchWorkerTest {

    private static final Duration LONG = Duration.ofSeconds(20);
    private static final String EOL = System.lineSeparator();

    @TempDir
    Path tempDir;

    private String gm;
    private BatchWorker worker;

    @BeforeEach
    void startWorker() throws IOException {
        gm = FakeGm.create(tempDir).toString();
        worker = start(0);
    }

    @AfterEach
    void closeWorker() {
        worker.close();
    }

    @Test
    void readsNoOutputOneLineAndMoreLines() {
        assertThat(run("nothing")).isEqualTo(new GMResult.Ok<>(""));
        assertThat(run("print", "one")).isEqualTo(new GMResult.Ok<>("one"));
        assertThat(run("lines")).isEqualTo(new GMResult.Ok<>("one" + EOL + "two"));
        assertThat(run("crlf")).isEqualTo(new GMResult.Ok<>("one" + EOL + "two"));
        assertThat(run("long", "100000").orElseThrow()).hasSize(100_000);
        assertThat(run("print", "after")).isEqualTo(new GMResult.Ok<>("after"));
        assertThat(worker.ping(LONG)).isTrue();
        assertThat(worker.uses()).isEqualTo(6);
        assertThat(worker.isHealthy()).isTrue();
        assertThat(worker.pid()).isPositive();
    }

    @ParameterizedTest
    @CsvSource({
            "die, partial",
            "die-lines, two"
    })
    void aProcessThatStopsGivesItsPartialOutput(String command, String output) {
        assertThat(run(command)).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                assertThat(failed.message()).contains("closed unexpectedly").contains(output));
        assertThat(worker.isHealthy()).isFalse();
        assertThat(run("nothing")).isInstanceOfSatisfying(GMResult.Failed.class, failed ->
                assertThat(failed.message()).contains("closed"));
    }

    @Test
    void aCommandToADeadProcessFails() throws Exception {
        ProcessHandle process = ProcessHandle.of(worker.pid()).orElseThrow();
        process.destroyForcibly();
        process.onExit().get(10, TimeUnit.SECONDS);
        assertThat(run("nothing")).isInstanceOf(GMResult.Failed.class);
        assertThat(worker.isHealthy()).isFalse();
        worker.closeGracefully();
    }

    @Test
    void aTimeoutStopsTheProcess() throws Exception {
        ProcessHandle process = ProcessHandle.of(worker.pid()).orElseThrow();
        Duration timeout = Duration.ofMillis(100);
        assertThat(worker.execute(List.of("hang"), timeout))
                .isInstanceOfSatisfying(GMResult.TimedOut.class, timedOut ->
                        assertThat(timedOut.timeout()).isEqualTo(timeout));
        assertThat(worker.isHealthy()).isFalse();
        process.onExit().get(10, TimeUnit.SECONDS);
    }

    @Test
    void zeroAndVeryLongTimeoutsDoNotStopTheCommand() {
        assertThat(worker.execute(List.of("print", "a"), Duration.ZERO)).isEqualTo(new GMResult.Ok<>("a"));
        assertThat(worker.execute(List.of("print", "a"), Duration.ofSeconds(-1))).isEqualTo(new GMResult.Ok<>("a"));
        assertThat(worker.execute(List.of("print", "a"), Duration.ofDays(200_000))).isEqualTo(new GMResult.Ok<>("a"));
    }

    @Test
    void anInvalidCommandDoesNotReachTheProcess() {
        assertThat(run("set", "-feedback", "off")).isInstanceOf(GMResult.Failed.class);
        assertThat(worker.uses()).isZero();
        assertThat(worker.isHealthy()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "print, abcde, true",
            "print, abcdef, false",
            "lines, '', false",
            "long, 100000, false"
    })
    void outputAboveTheLimitStopsTheProcess(String command, String value, boolean accepted) throws IOException {
        try (var limited = new Closing(start(5))) {
            GMResult<String> result = limited.worker().execute(List.of(command, value), LONG);
            assertThat(result.isOk()).isEqualTo(accepted);
            assertThat(limited.worker().isHealthy()).isEqualTo(accepted);
            if (!accepted) {
                assertThat(result).isInstanceOf(GMResult.ResourceLimitExceeded.class);
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "gm convert: Unable to open file (a.png) [No such file].  | InvalidImage",
            "gm convert: Unable to open file (a.png)                  | InvalidImage",
            "Unable to access configuration file                      | InvalidImage",
            "Unable to read font                                      | InvalidImage",
            "Unable to write blob                                     | InvalidImage",
            "Corrupt image                                            | InvalidImage",
            "No decode delegate for this image format                 | InvalidImage",
            "Memory allocation failed                                 | ResourceLimitExceeded",
            "Pixel limit exceeded                                     | ResourceLimitExceeded",
            "Unrecognized command                                     | Failed"
    })
    void classifiesEachErrorMessage(String message, String expected) {
        assertThat(run("fail", message)).extracting(result -> result.getClass().getSimpleName()).isEqualTo(expected);
    }

    @Test
    void closeStopsTheChildProcesses() throws Exception {
        ProcessHandle child = ProcessHandle.of(Long.parseLong(run("child").orElseThrow())).orElseThrow();
        worker.close();
        child.onExit().get(10, TimeUnit.SECONDS);
        assertThat(worker.isAlive()).isFalse();
    }

    @Test
    void gracefulCloseStopsAProcessThatIgnoresExitAndTerm() throws Exception {
        ProcessHandle process = ProcessHandle.of(worker.pid()).orElseThrow();
        assertThat(run("stubborn").orElseThrow()).isEqualTo("ready");
        worker.closeGracefully();
        process.onExit().get(10, TimeUnit.SECONDS);
        worker.closeGracefully();
    }

    @Test
    void anInterruptedCloseStopsTheProcessAndKeepsTheInterrupt() throws Exception {
        ProcessHandle process = ProcessHandle.of(worker.pid()).orElseThrow();
        assertThat(run("stubborn").orElseThrow()).isEqualTo("ready");
        Thread.currentThread().interrupt();
        try {
            worker.closeGracefully();
        } finally {
            assertThat(Thread.interrupted()).isTrue();
        }
        process.onExit().get(10, TimeUnit.SECONDS);
    }

    private BatchWorker start(int maxOutputChars) throws IOException {
        return BatchWorker.start(gm, true, Map.of("OMP_NUM_THREADS", "1"), maxOutputChars);
    }

    private GMResult<String> run(String... command) {
        return worker.execute(List.of(command), LONG);
    }

    private record Closing(BatchWorker worker) implements AutoCloseable {
        @Override
        public void close() {
            worker.close();
        }
    }
}
