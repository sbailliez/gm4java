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
package org.gm4java.benchmarks;

import org.openjdk.jmh.profile.GCProfiler;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;

/**
 * Executable entry point for the {@code gm4java-benchmarks} JMH suite.
 * Pass {@code --quick} for a compact 4-workload run (including 1/4/8-thread scaling and GC profiling),
 * or pass standard JMH CLI arguments.
 */
public final class BenchmarkRunner {
    private static final int QUICK_WARMUPS = 2;
    private static final int QUICK_ITERATIONS = 3;
    private static final int[] SCALING_THREADS = { 1, 4, 8 };

    private BenchmarkRunner() {
    }

    /**
     * Runs the benchmark suite.
     *
     * @param args
     *            {@code --quick} or standard JMH command-line arguments
     * @throws Exception
     *             if JMH fails to execute
     */
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--quick".equals(args[0])) {
            runQuickSuite();
            return;
        }
        org.openjdk.jmh.Main.main(args);
    }

    private static void runQuickSuite() throws Exception {
        Options singleThread = new OptionsBuilder()
                .include(IdentifyBenchmark.class.getSimpleName())
                .include(ResizeBenchmark.class.getSimpleName())
                .include(FanOutBenchmark.class.getSimpleName())
                .warmupIterations(QUICK_WARMUPS)
                .warmupTime(TimeValue.seconds(1))
                .measurementIterations(QUICK_ITERATIONS)
                .measurementTime(TimeValue.seconds(1))
                .forks(1)
                .jvmArgsAppend("--enable-native-access=ALL-UNNAMED")
                .addProfiler(GCProfiler.class)
                .build();
        new Runner(singleThread).run();

        for (int threads : SCALING_THREADS) {
            Options scaling = new OptionsBuilder()
                    .include(ConcurrencyBenchmark.class.getSimpleName())
                    .threads(threads)
                    .warmupIterations(QUICK_WARMUPS)
                    .warmupTime(TimeValue.seconds(1))
                    .measurementIterations(QUICK_ITERATIONS)
                    .measurementTime(TimeValue.seconds(1))
                    .forks(1)
                    .jvmArgsAppend("--enable-native-access=ALL-UNNAMED")
                    .build();
            new Runner(scaling).run();
        }
    }
}
