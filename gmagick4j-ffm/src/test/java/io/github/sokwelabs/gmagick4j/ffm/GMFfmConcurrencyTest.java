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
package io.github.sokwelabs.gmagick4j.ffm;

import io.github.sokwelabs.gmagick4j.ffm.enums.FilterType;
import io.github.sokwelabs.gmagick4j.ffm.wand.MagickWand;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class GMFfmConcurrencyTest {
    @BeforeAll
    static void checkNativeAvailable() {
        NativeTestSupport.requireOrAssumeNative();
    }

    @Test
    void processesImagesConcurrentlyAcrossVirtualAndPlatformThreads() throws Exception {
        byte[] source = MagickWandIntegrationTest.createPngBytes(128, 128, new Color(100, 50, 200));

        try (var vExec = Executors.newVirtualThreadPerTaskExecutor();
                var pExec = Executors.newFixedThreadPool(4)) {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                tasks.add(() -> GMFfm.run(session -> {
                    byte[] out = session.readBytes(source)
                            .resize(48, 48, FilterType.LANCZOS, 1.0)
                            .writeBytes("PNG");
                    return out.length;
                }));
            }
            for (Future<Integer> f : vExec.invokeAll(tasks)) {
                assertThat(f.get()).isPositive();
            }
            for (Future<Integer> f : pExec.invokeAll(tasks)) {
                assertThat(f.get()).isPositive();
            }
        }
        assertThat(GMFfm.activeSessionCount()).isEqualTo(0);
    }

    @Test
    void enforcesThreadConfinementOnSessionArena() throws Exception {
        AtomicReference<Throwable> crossThreadError = new AtomicReference<>();
        try (GMSession session = GMFfm.open()) {
            MagickWand wand = session.newWand();
            Thread other = Thread.ofPlatform().start(() -> {
                try {
                    wand.setSizeHint(16, 16);
                } catch (Throwable t) {
                    crossThreadError.set(t);
                }
            });
            other.join();
        }
        assertThat(crossThreadError.get()).isInstanceOf(WrongThreadException.class);
    }
}
