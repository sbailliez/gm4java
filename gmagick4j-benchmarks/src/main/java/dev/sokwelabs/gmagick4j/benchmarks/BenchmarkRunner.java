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
package dev.sokwelabs.gmagick4j.benchmarks;

import org.openjdk.jmh.profile.GCProfiler;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;

/**
 * Executable entry point for the {@code gmagick4j-benchmarks} JMH suite.
 * Pass {@code --quick} for GM-only runs, {@code --quick-vips} (or {@code --quick --with-vips}) to include
 * {@code vips-ffm} comparisons, {@code --vips-only} for {@code vips-ffm} only, or standard JMH CLI arguments.
 */
public final class BenchmarkRunner {
    private static final int QUICK_WARMUPS = 2;
    private static final int QUICK_ITERATIONS = 3;
    private static final int[] SCALING_THREADS = { 1, 4, 8 };

    /** The fixed heap has the same size in each run, so a memory difference comes from native code. */
    private static final String[] JVM_ARGS = {
        "--enable-native-access=ALL-UNNAMED", "-Xms512m", "-Xmx512m", "-XX:+AlwaysPreTouch"
    };
    private static final boolean LINUX = "Linux".equals(System.getProperty("os.name"));

    private BenchmarkRunner() {
    }

    /**
     * Runs the benchmark suite.
     *
     * @param args
     *            {@code --quick}, {@code --quick-vips}, {@code --vips-only}, or standard JMH CLI arguments
     * @throws Exception
     *             if JMH fails to execute
     */
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--quick".equals(args[0])) {
            runQuickSuite(true, false);
            return;
        }
        if ((args.length == 1 && "--quick-vips".equals(args[0]))
                || (args.length == 2 && "--quick".equals(args[0]) && "--with-vips".equals(args[1]))) {
            runQuickSuite(true, true);
            return;
        }
        if (args.length == 1 && "--vips-only".equals(args[0])) {
            runQuickSuite(false, true);
            return;
        }
        org.openjdk.jmh.Main.main(args);
    }

    private static void runQuickSuite(boolean includeGm, boolean includeVips) throws Exception {
        OptionsBuilder singleBuilder = new OptionsBuilder();
        if (includeGm) {
            singleBuilder
                    .include(exactClassPattern(IdentifyBenchmark.class))
                    .include(exactClassPattern(ResizeBenchmark.class))
                    .include(exactClassPattern(FanOutBenchmark.class));
        }
        if (includeVips) {
            singleBuilder
                    .include(exactClassPattern(VipsIdentifyBenchmark.class))
                    .include(exactClassPattern(VipsResizeBenchmark.class))
                    .include(exactClassPattern(VipsFanOutBenchmark.class));
        }
        addResourceProfiler(singleBuilder);
        Options singleThread = singleBuilder
                .warmupIterations(QUICK_WARMUPS)
                .warmupTime(TimeValue.seconds(1))
                .measurementIterations(QUICK_ITERATIONS)
                .measurementTime(TimeValue.seconds(1))
                .forks(1)
                .jvmArgsAppend(JVM_ARGS)
                .addProfiler(GCProfiler.class)
                .build();
        new Runner(singleThread).run();

        for (int threads : SCALING_THREADS) {
            OptionsBuilder scalingBuilder = new OptionsBuilder();
            if (includeGm) {
                scalingBuilder.include(exactClassPattern(ConcurrencyBenchmark.class));
            }
            if (includeVips) {
                scalingBuilder.include(exactClassPattern(VipsConcurrencyBenchmark.class));
            }
            addResourceProfiler(scalingBuilder);
            Options scaling = scalingBuilder
                    .threads(threads)
                    .warmupIterations(QUICK_WARMUPS)
                    .warmupTime(TimeValue.seconds(1))
                    .measurementIterations(QUICK_ITERATIONS)
                    .measurementTime(TimeValue.seconds(1))
                    .forks(1)
                    .jvmArgsAppend(JVM_ARGS)
                    .build();
            new Runner(scaling).run();
        }
    }

    private static void addResourceProfiler(OptionsBuilder builder) {
        if (LINUX) {
            builder.include(exactClassPattern(BaselineBenchmark.class)).addProfiler(ProcessTreeProfiler.class);
        }
    }

    private static String exactClassPattern(Class<?> benchmarkClass) {
        return "\\." + benchmarkClass.getSimpleName() + "\\.";
    }
}
