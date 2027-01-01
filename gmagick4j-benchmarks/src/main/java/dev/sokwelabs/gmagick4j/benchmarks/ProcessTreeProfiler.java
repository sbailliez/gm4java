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

import org.openjdk.jmh.infra.BenchmarkParams;
import org.openjdk.jmh.infra.IterationParams;
import org.openjdk.jmh.profile.InternalProfiler;
import org.openjdk.jmh.profile.ProfilerException;
import org.openjdk.jmh.results.AggregationPolicy;
import org.openjdk.jmh.results.IterationResult;
import org.openjdk.jmh.results.Result;
import org.openjdk.jmh.results.ScalarResult;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.LongStream;

/**
 * Measures the CPU time per operation and the peak memory of the JVM and all its child processes, on Linux. A profiler
 * of the JVM only would not see the work that {@code GMClient} does in {@code gm} processes. Memory is the proportional
 * set size (PSS), so the pages that the {@code gm} workers share count one time.
 */
public final class ProcessTreeProfiler implements InternalProfiler {
    private static final Path PROC = Path.of("/proc");
    private static final long SAMPLE_MILLIS = 50;
    /** The kernel always gives these values in ticks of 1/100 s. */
    private static final double MILLIS_PER_TICK = 10.0;
    private static final double KIB_PER_MIB = 1024.0;
    /** Index after the command name in {@code /proc/<pid>/stat}: utime, stime, cutime, and cstime. */
    private static final int FIRST_CPU_FIELD = 11;
    private static final int CPU_FIELDS = 4;

    private volatile boolean running;
    private volatile long peakKib;
    private Thread sampler = new Thread();
    private long startTicks;

    /**
     * Makes the profiler. JMH calls this constructor.
     *
     * @throws ProfilerException
     *             if the operating system is not Linux
     */
    public ProcessTreeProfiler() throws ProfilerException {
        if (!Files.isReadable(PROC.resolve("self/smaps_rollup"))) {
            throw new ProfilerException("ProcessTreeProfiler needs /proc/self/smaps_rollup of Linux");
        }
    }

    @Override
    public String getDescription() {
        return "CPU time and memory of the JVM and its child processes (Linux)";
    }

    @Override
    public void beforeIteration(BenchmarkParams benchmarkParams, IterationParams iterationParams) {
        peakKib = 0;
        running = true;
        sampler = Thread.ofPlatform().daemon().name("process-tree-profiler").start(this::sample);
        startTicks = processTree().map(ProcessTreeProfiler::cpuTicks).sum();
    }

    @Override
    public List<? extends Result<?>> afterIteration(
            BenchmarkParams benchmarkParams, IterationParams iterationParams, IterationResult result) {
        double cpuMillis = (processTree().map(ProcessTreeProfiler::cpuTicks).sum() - startTicks) * MILLIS_PER_TICK;
        running = false;
        try {
            sampler.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long operations = Math.max(1, result.getMetadata().getAllOps());
        return List.of(
                new ScalarResult("tree.cpu", cpuMillis / operations, "ms/op", AggregationPolicy.AVG),
                new ScalarResult("tree.peakMemory", peakKib / KIB_PER_MIB, "MiB", AggregationPolicy.MAX));
    }

    private void sample() {
        while (running) {
            peakKib = Math.max(peakKib, processTree().map(ProcessTreeProfiler::pssKib).sum());
            try {
                Thread.sleep(SAMPLE_MILLIS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static LongStream processTree() {
        ProcessHandle self = ProcessHandle.current();
        return LongStream.concat(LongStream.of(self.pid()), self.descendants().mapToLong(ProcessHandle::pid));
    }

    /** CPU time of the process and of its children that ended. A process that ended gives 0. */
    private static long cpuTicks(long pid) {
        String stat = read(pid, "stat");
        String[] fields = stat.substring(stat.lastIndexOf(')') + 1).trim().split(" ");
        long ticks = 0;
        for (int i = FIRST_CPU_FIELD; i < FIRST_CPU_FIELD + CPU_FIELDS && i < fields.length; i++) {
            ticks += Long.parseLong(fields[i]);
        }
        return ticks;
    }

    private static long pssKib(long pid) {
        return read(pid, "smaps_rollup").lines()
                .filter(line -> line.startsWith("Pss:"))
                .mapToLong(line -> Long.parseLong(line.replaceAll("\\D", "")))
                .sum();
    }

    private static String read(long pid, String file) {
        try (FileInputStream in = new FileInputStream(PROC.resolve(Long.toString(pid)).resolve(file).toFile())) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
