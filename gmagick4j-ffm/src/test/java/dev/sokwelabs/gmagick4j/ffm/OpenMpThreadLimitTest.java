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
package dev.sokwelabs.gmagick4j.ffm;

import dev.sokwelabs.gmagick4j.ffm.enums.ResourceType;
import dev.sokwelabs.gmagick4j.ffm.wand.MagickWand;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.parallel.Isolated;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Asks OpenMP how many threads the current thread can use. The GraphicsMagick of Homebrew has no OpenMP. */
@Isolated
@EnabledOnOs(OS.LINUX)
class OpenMpThreadLimitTest {
    private static MethodHandle getMaxThreads;
    private static MethodHandle setNumThreads;

    @BeforeAll
    static void findOpenMp() {
        assumeTrue(GMFfm.isAvailable());
        GMFfm.ensureInitialized();
        SymbolLookup openMp = SymbolLookup.libraryLookup("libgomp.so.1", Arena.global());
        getMaxThreads = Linker.nativeLinker().downcallHandle(
                openMp.findOrThrow("omp_get_max_threads"), FunctionDescriptor.of(ValueLayout.JAVA_INT));
        setNumThreads = Linker.nativeLinker().downcallHandle(
                openMp.findOrThrow("omp_set_num_threads"), FunctionDescriptor.ofVoid(ValueLayout.JAVA_INT));
    }

    /** Another setting in this thread shows that the wand applies the limit, whatever the number of CPUs. */
    private static int maxThreadsAfterWandCall() {
        return GMFfm.run(session -> maxThreadsAfter(() -> session.newWand().setSizeHint(10, 10)));
    }

    @Test
    void limitsOpenMpInAThreadThatDidNotInitializeGraphicsMagick() throws Exception {
        FutureTask<Integer> task = new FutureTask<>(OpenMpThreadLimitTest::maxThreadsAfterWandCall);
        Thread.ofPlatform().start(task);
        assertThat(task.get()).isEqualTo(1);
    }

    @Test
    void limitsOpenMpForEachCallOfAVirtualThread() throws Exception {
        FutureTask<Integer> task = new FutureTask<>(() -> {
            assertThat(maxThreadsAfterWandCall()).isEqualTo(1);
            return maxThreadsAfterWandCall();
        });
        Thread.ofVirtual().start(task);
        assertThat(task.get()).isEqualTo(1);
    }

    @Test
    void limitsOpenMpForReadWriteAndClone() throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB), "png", png);
        byte[] image = png.toByteArray();
        FutureTask<List<Integer>> task = new FutureTask<>(() -> GMFfm.run(session -> {
            MagickWand wand = session.readBytes(image);
            return List.of(
                    maxThreadsAfter(() -> wand.writeBytes("PNG")),
                    maxThreadsAfter(wand::cloneWand),
                    maxThreadsAfter(() -> session.readBytes(image)));
        }));
        Thread.ofVirtual().start(task);
        assertThat(task.get()).containsExactly(1, 1, 1);
    }

    private static int maxThreadsAfter(Runnable call) {
        try {
            setNumThreads.invokeExact(7);
            call.run();
            return (int) getMaxThreads.invokeExact();
        } catch (Throwable e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void appliesANewLimitToAThreadThatIsInUse() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            assertThat(pool.submit(OpenMpThreadLimitTest::maxThreadsAfterWandCall).get()).isEqualTo(1);
            GMFfm.setResourceLimit(ResourceType.THREADS, 2);
            try {
                assertThat(pool.submit(OpenMpThreadLimitTest::maxThreadsAfterWandCall).get()).isEqualTo(2);
            } finally {
                GMFfm.setResourceLimit(ResourceType.THREADS, 1);
            }
        }
    }
}
