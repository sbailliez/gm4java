/*
 * Copyright (c) 2011 Original Authors
 * Modified in 2026 by the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.engine.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

@ExtendWith(MockitoExtension.class)
class GMProcessFactoryImplTest {

    @Mock
    private ReaderWriterProcess.Factory factory;
    @Mock
    private ReaderWriterProcess process;

    private String version = "1.3.22";
    private final String releaseDate = "2015-11-07";
    private final String quality = "Q16";
    private final String fakeGMOutputFormat = "GraphicsMagick %s %s %s http://www.GraphicsMagick.org/\n"
            + "Copyright (C) 2002-%s GraphicsMagick Group.";
    private final String gmPath = "/somewhere/gm";

    private GMProcessFactoryImpl sut;

    @BeforeEach
    void setUp() throws Exception {
        lenient().when(factory.getProcess(anyMap(), anyString(), anyString(), any(String[].class)))
                .thenReturn(mock(ReaderWriterProcess.class));
        lenient().when(factory.getProcess(anyMap(), anyString(), anyString(), eq(gmPath), eq("version")))
                .thenReturn(process);
        this.sut = new GMProcessFactoryImpl(factory, gmPath);
    }

    @Test
    void builder_returnsFactory() {
        GMProcessFactory built = GMProcessFactoryImpl.BUILDER.buildFactory(gmPath, Map.of("OMP_NUM_THREADS", "1"));
        assertThat(built.getGMPath()).isEqualTo(gmPath);
    }

    @Test
    void getVersion_skipsLeadingWarningLinesBeforeBanner() throws Exception {
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(
                "OMP: Warning #1: sample warning\n\n" + fakeGMOutput())));

        assertThat(sut.getVersion()).isEqualTo(GMVersion.parse(version));
        verify(process).destroy();
    }

    @Test
    void getVersion_chokes_onNonNumericVersionToken() {
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader("GraphicsMagick abcdef Q16")));
        assertThatThrownBy(() -> sut.getVersion())
                .isInstanceOf(IOException.class)
                .hasMessageContaining("Could not parse");
        verify(process).destroy();
    }

    @Test
    void getVersion_chokes_onEmptyResponseFromGM() {
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader("")));
        assertThatThrownBy(() -> sut.getVersion())
                .isInstanceOf(IOException.class);
        verify(process).destroy();
    }

    @Test
    void getVersion_chokes_onMalformedVersionLine() {
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader("InvalidBanner")));
        assertThatThrownBy(() -> sut.getVersion())
                .isInstanceOf(IOException.class);
        verify(process).destroy();
    }

    @Test
    void getVersion_chokes_whenFailedToStartGMProcess() throws Exception {
        when(factory.getProcess(anyMap(), anyString(), anyString(), any(String[].class)))
                .thenThrow(new IOException("not found"));
        assertThatThrownBy(() -> sut.getVersion()).isInstanceOf(IOException.class);
    }

    @Test
    void defaultGMPath_fallsBackAndUsesResolvedPathForVersionAndBatch() throws Exception {
        Path fallbackPath = Path.of("/opt/homebrew/bin/gm");
        AtomicInteger resolverCalls = new AtomicInteger();
        when(factory.getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, "gm", "version"))
                .thenThrow(new IOException("Cannot run program \"gm\""));
        when(factory.getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, fallbackPath.toString(), "version"))
                .thenReturn(process);
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(fakeGMOutput())));

        sut = new GMProcessFactoryImpl(
                factory,
                Constants.DEFAULT_GM_PATH,
                Map.of(),
                java.time.Duration.ofSeconds(10),
                () -> {
                    resolverCalls.incrementAndGet();
                    return Optional.of(fallbackPath);
                });

        assertThat(sut.getVersion()).isEqualTo(GMVersion.parse(version));
        assertThat(sut.getGMPath()).isEqualTo(Constants.DEFAULT_GM_PATH);
        assertThat(resolverCalls.get()).isEqualTo(1);

        sut.getProcess();
        ArgumentCaptor<String[]> cmdCaptor = ArgumentCaptor.forClass(String[].class);
        verify(factory, times(3)).getProcess(anyMap(), anyString(), anyString(), cmdCaptor.capture());
        assertThat(cmdCaptor.getAllValues().get(2)[0]).isEqualTo(fallbackPath.toString());
    }

    @Test
    void defaultGMPath_rethrowsOriginalErrorWhenFallbackMissingSameOrFails() throws Exception {
        IOException primary = new IOException("gm missing");
        IOException secondary = new IOException("fallback missing");
        Path fallbackPath = Path.of("/opt/homebrew/bin/gm");
        when(factory.getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, "gm", "version"))
                .thenThrow(primary);
        when(factory.getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, fallbackPath.toString(), "version"))
                .thenThrow(secondary);

        sut = new GMProcessFactoryImpl(
                factory, "gm", Map.of(), java.time.Duration.ofSeconds(10), Optional::empty);
        assertThatThrownBy(() -> sut.getVersion()).isSameAs(primary);

        sut = new GMProcessFactoryImpl(
                factory, "gm", Map.of(), java.time.Duration.ofSeconds(10), () -> Optional.of(Path.of("gm")));
        assertThatThrownBy(() -> sut.getVersion()).isSameAs(primary);

        sut = new GMProcessFactoryImpl(
                factory, "gm", Map.of(), java.time.Duration.ofSeconds(10), () -> Optional.of(fallbackPath));
        assertThatThrownBy(() -> sut.getVersion())
                .isSameAs(primary)
                .hasSuppressedException(secondary);
    }

    @Test
    void explicitGMPath_neverInvokesFallbackResolver() throws Exception {
        AtomicInteger resolverCalls = new AtomicInteger();
        when(factory.getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version"))
                .thenThrow(new IOException("explicit missing"));
        sut = new GMProcessFactoryImpl(
                factory, gmPath, Map.of(), java.time.Duration.ofSeconds(10), () -> {
                    resolverCalls.incrementAndGet();
                    return Optional.of(Path.of("/opt/homebrew/bin/gm"));
                });

        assertThatThrownBy(() -> sut.getVersion()).isInstanceOf(IOException.class);
        assertThat(resolverCalls.get()).isZero();
    }

    @Test
    void getVersion_callsGMProcessAndExtractsVersion() throws Exception {
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(fakeGMOutput())));

        GMVersion result = sut.getVersion();
        assertThat(result).isEqualTo(GMVersion.parse(version));

        verify(factory).getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version");
        verify(process).destroy();
    }

    @Test
    void getVersion_callsGMProcessOnlyOnce() throws Exception {
        version = "1.1.1";
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(fakeGMOutput())));

        GMVersion result = sut.getVersion();
        assertThat(sut.getVersion()).isSameAs(result);
        assertThat(result.toString()).isEqualTo(this.version);

        verify(factory, times(1)).getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version");
    }

    @Test
    void getVersion_timesOutAndDestroysHungVersionProcess() throws Exception {
        sut = new GMProcessFactoryImpl(factory, gmPath, Map.of(), java.time.Duration.ofMillis(50));
        CountDownLatch destroyed = new CountDownLatch(1);
        org.mockito.Mockito.doAnswer(inv -> {
            destroyed.countDown();
            return null;
        }).when(process).destroy();
        BufferedReader hangingReader = mock(BufferedReader.class);
        when(hangingReader.readLine()).thenAnswer(inv -> {
            assertThat(destroyed.await(2, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            throw new IOException("closed");
        });
        when(process.getReader()).thenReturn(hangingReader);

        assertThatThrownBy(() -> sut.getVersion())
                .isInstanceOf(IOException.class)
                .hasMessageContaining("Timed out");
    }

    @Test
    void getVersion_isThreadSafeAndDetectsOnlyOnce() throws Exception {
        version = "1.3.49";
        when(process.getReader()).thenAnswer(invocation -> new BufferedReader(new StringReader(fakeGMOutput())));

        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<GMVersion>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit((Callable<GMVersion>) () -> {
                    start.await();
                    return sut.getVersion();
                }));
            }
            start.countDown();
            for (Future<GMVersion> future : futures) {
                assertThat(future.get()).isEqualTo(new GMVersion(1, 3, 49));
            }
        }
        verify(factory, times(1)).getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version");
    }

    @Test
    void getProcess_assignsUniqueRandomSentinelsAndForwardsEnvironment() throws Exception {
        Map<String, String> env = Map.of("OMP_NUM_THREADS", "1");
        sut = new GMProcessFactoryImpl(factory, gmPath, env);
        version = "1.3.49";
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(fakeGMOutput())));

        sut.getProcess();
        sut.getProcess();

        ArgumentCaptor<String> passCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> failCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String[]> cmdCaptor = ArgumentCaptor.forClass(String[].class);
        verify(factory, times(1)).getProcess(env, Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version");
        verify(factory, times(3)).getProcess(
                eq(env), passCaptor.capture(), failCaptor.capture(), cmdCaptor.capture());

        List<String> passes = passCaptor.getAllValues().subList(1, 3);
        List<String> fails = failCaptor.getAllValues().subList(1, 3);
        assertThat(passes.get(0)).startsWith("__GMAGICK4J_OK_").isNotEqualTo(passes.get(1));
        assertThat(fails.get(0)).startsWith("__GMAGICK4J_NG_").isNotEqualTo(fails.get(1));
        assertThat(cmdCaptor.getAllValues().get(1))
                .containsSequence("-pass", passes.get(0), "-fail", fails.get(0));
    }

    @Test
    void getGMPath_returnsPathPassedToConstructor() {
        assertThat(sut.getGMPath()).isEqualTo(gmPath);

        String expectedPath = "new path";
        sut = new GMProcessFactoryImpl(factory, expectedPath);
        assertThat(sut.getGMPath()).isEqualTo(expectedPath);
    }

    @ParameterizedTest
    @ValueSource(strings = { "1.3.22", "1.3.49", "1.10.1", "2.0.0" })
    void getProcess_doesNotUseSafeMode_onModernVersions(String gmVersion) throws Exception {
        getProcessVersionTest(gmVersion, false);
    }

    @ParameterizedTest
    @ValueSource(strings = { "1.3.21", "1.3.3", "1.0.0" })
    void getProcess_usesSafeMode_onOlderVersions(String gmVersion) throws Exception {
        getProcessVersionTest(gmVersion, true);
    }

    @Test
    void gmVersion_parsesAndComparesProperly() {
        assertThat(GMVersion.parse("1.3.21")).isLessThan(GMVersion.parse("1.3.22"));
        assertThat(GMVersion.parse("1.3.22")).isLessThan(GMVersion.parse("1.3.49"));
        assertThat(GMVersion.parse("1.3.49")).isLessThan(GMVersion.parse("1.10.1"));
        assertThat(GMVersion.parse("1.10.1")).isLessThan(GMVersion.parse("2.0.0"));
        assertThat(GMVersion.parse("1.4")).isEqualTo(new GMVersion(1, 4, 0));
        assertThat(GMVersion.parse("2")).isEqualTo(new GMVersion(2, 0, 0));
        assertThat(GMVersion.parse("1.3.49-beta1")).isEqualTo(new GMVersion(1, 3, 49));
        assertThatThrownBy(() -> GMVersion.parse(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMVersion.parse("not-a-version")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMVersion.parse("   ")).isInstanceOf(IllegalArgumentException.class);
    }

    private void getProcessVersionTest(String gmVersion, boolean expectSafeMode) throws Exception {
        this.version = gmVersion;
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(fakeGMOutput())));

        ReaderWriterProcess result = sut.getProcess();
        assertThat(result).isNotNull();

        ArgumentCaptor<String[]> cmdCaptor = ArgumentCaptor.forClass(String[].class);
        ArgumentCaptor<String> passCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> failCaptor = ArgumentCaptor.forClass(String.class);
        verify(factory).getProcess(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version");
        verify(factory, times(2)).getProcess(
                eq(Map.of()), passCaptor.capture(), failCaptor.capture(), cmdCaptor.capture());
        List<String> cmd = Arrays.asList(cmdCaptor.getAllValues().get(1));
        if (expectSafeMode) {
            assertThat(cmd).containsSequence("-safe-mode", "on");
        } else {
            assertThat(cmd).doesNotContain("-safe-mode");
        }
        verifyNoMoreInteractions(factory);
    }

    private String fakeGMOutput() {
        return String.format(fakeGMOutputFormat, version, releaseDate, quality, releaseDate.split("-")[0]);
    }
}
