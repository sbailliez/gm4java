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
package org.gm4java.client;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * Zero-dependency bulkhead worker pool backed by {@link Semaphore} and virtual threads, with RSS-aware, use-count, and
 * wall-clock-lifetime worker retirement plus optional asynchronous replacement warm-up.
 */
final class BulkheadPool implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(BulkheadPool.class);
    private static final Duration MAX_NANOS_DURATION = Duration.ofNanos(Long.MAX_VALUE);

    @FunctionalInterface
    interface WorkerFactory {
        BatchWorker create() throws IOException;
    }

    private enum RetireReason {
        NONE,
        ERROR,
        RSS,
        USE_COUNT,
        LIFETIME
    }

    private final WorkerFactory workerFactory;
    private final ProcessRssReader.RssProvider rssProvider;
    private final LongSupplier clockNanos;
    private final int maxWorkers;
    private final Duration borrowTimeout;
    private final int maxWorkerUses;
    private final Duration maxWorkerLifetime;
    private final long maxWorkerRssBytes;
    private final boolean asyncReplacement;

    private final Semaphore permits;
    private final ConcurrentLinkedDeque<BatchWorker> idle = new ConcurrentLinkedDeque<>();
    private final Set<BatchWorker> allWorkers = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicInteger activeCount = new AtomicInteger();
    private final AtomicLong createdCount = new AtomicLong();
    private final AtomicLong retiredForRss = new AtomicLong();
    private final AtomicLong retiredForUseCount = new AtomicLong();
    private final AtomicLong retiredForLifetime = new AtomicLong();
    private final AtomicLong destroyedOnError = new AtomicLong();

    BulkheadPool(
            WorkerFactory workerFactory,
            GMClientConfig config,
            int maxWorkers,
            ProcessRssReader.RssProvider rssProvider,
            LongSupplier clockNanos) {
        this.workerFactory = Objects.requireNonNull(workerFactory, "workerFactory");
        this.rssProvider = Objects.requireNonNull(rssProvider, "rssProvider");
        this.clockNanos = Objects.requireNonNull(clockNanos, "clockNanos");
        this.maxWorkers = maxWorkers;
        this.borrowTimeout = config.borrowTimeout();
        this.maxWorkerUses = config.maxWorkerUses();
        this.maxWorkerLifetime = config.maxWorkerLifetime();
        this.maxWorkerRssBytes = config.maxWorkerRssBytes();
        this.asyncReplacement = config.asyncReplacement();
        this.permits = new Semaphore(maxWorkers, true);
    }

    int activeCount() {
        return activeCount.get();
    }

    int idleCount() {
        return idle.size();
    }

    long createdCount() {
        return createdCount.get();
    }

    long retiredForRss() {
        return retiredForRss.get();
    }

    long retiredForUseCount() {
        return retiredForUseCount.get();
    }

    long retiredForLifetime() {
        return retiredForLifetime.get();
    }

    long destroyedOnError() {
        return destroyedOnError.get();
    }

    boolean isHealthy(Duration pingTimeout) {
        if (closed.get()) {
            return false;
        }
        BatchWorker worker = borrowOrNull(pingTimeout);
        if (worker == null) {
            return false;
        }
        boolean ok = false;
        try {
            ok = worker.ping(pingTimeout);
            return ok;
        } finally {
            activeCount.decrementAndGet();
            release(worker, ok ? RetireReason.NONE : RetireReason.ERROR);
        }
    }

    GMResult<String> execute(List<String> command, Duration timeout) {
        if (closed.get()) {
            return new GMResult.Failed<>("GMClient is closed", null);
        }
        try {
            if (!acquirePermit()) {
                return new GMResult.TimedOut<>(
                        borrowTimeout, "Timed out waiting for a GraphicsMagick worker after " + borrowTimeout);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new GMResult.Failed<>("Interrupted while waiting for a GraphicsMagick worker", e);
        }
        if (closed.get()) {
            permits.release();
            return new GMResult.Failed<>("GMClient is closed", null);
        }

        BatchWorker worker;
        try {
            worker = obtainWorker();
        } catch (IOException e) {
            permits.release();
            return new GMResult.Failed<>("Failed to start GraphicsMagick worker: " + e.getMessage(), e);
        }

        activeCount.incrementAndGet();
        GMResult<String> result;
        try {
            result = worker.execute(command, timeout);
        } catch (Throwable t) {
            activeCount.decrementAndGet();
            release(worker, RetireReason.ERROR);
            throw t;
        }
        activeCount.decrementAndGet();
        RetireReason reason = classifyAfterExecution(worker, result);
        release(worker, reason);
        return result;
    }

    private BatchWorker obtainWorker() throws IOException {
        BatchWorker candidate;
        while ((candidate = idle.pollFirst()) != null) {
            if (candidate.isHealthy()) {
                return candidate;
            }
            discardWorker(candidate, RetireReason.ERROR);
        }
        return createWorker();
    }

    private BatchWorker createWorker() throws IOException {
        BatchWorker worker = workerFactory.create();
        allWorkers.add(worker);
        createdCount.incrementAndGet();
        if (closed.get()) {
            allWorkers.remove(worker);
            worker.close();
            throw new IOException("GMClient is closed");
        }
        return worker;
    }

    private RetireReason classifyAfterExecution(BatchWorker worker, GMResult<String> result) {
        if (!worker.isHealthy()
                || result instanceof GMResult.TimedOut<?>
                || result instanceof GMResult.ResourceLimitExceeded<?>
                || (result instanceof GMResult.Failed<?> && !worker.isAlive())) {
            return RetireReason.ERROR;
        }
        if (maxWorkerUses > 0 && worker.uses() >= maxWorkerUses) {
            return RetireReason.USE_COUNT;
        }
        if (!maxWorkerLifetime.isZero() && !maxWorkerLifetime.isNegative()) {
            Duration age = Duration.ofNanos(clockNanos.getAsLong() - worker.createdNanos());
            if (age.compareTo(maxWorkerLifetime) >= 0) {
                return RetireReason.LIFETIME;
            }
        }
        if (maxWorkerRssBytes > 0L) {
            OptionalLong rss = rssProvider.readRssBytes(worker.pid());
            if (rss.isPresent() && rss.getAsLong() > maxWorkerRssBytes) {
                return RetireReason.RSS;
            }
        }
        return RetireReason.NONE;
    }

    private void release(BatchWorker worker, RetireReason reason) {
        boolean shouldWarm = false;
        try {
            if (closed.get()) {
                discardWorker(worker, reason == RetireReason.NONE ? RetireReason.NONE : reason);
                return;
            }
            if (reason == RetireReason.NONE && worker.isHealthy()) {
                idle.addFirst(worker);
                if (closed.get() && idle.remove(worker)) {
                    discardWorker(worker, RetireReason.NONE);
                }
                return;
            }
            discardWorker(worker, reason);
            shouldWarm = asyncReplacement && !closed.get() && idle.size() < maxWorkers;
        } finally {
            permits.release();
        }
        if (shouldWarm) {
            scheduleAsyncWarmup();
        }
    }

    private void discardWorker(BatchWorker worker, RetireReason reason) {
        allWorkers.remove(worker);
        switch (reason) {
            case RSS -> {
                retiredForRss.incrementAndGet();
                worker.closeGracefully();
            }
            case USE_COUNT -> {
                retiredForUseCount.incrementAndGet();
                worker.closeGracefully();
            }
            case LIFETIME -> {
                retiredForLifetime.incrementAndGet();
                worker.closeGracefully();
            }
            case ERROR -> {
                destroyedOnError.incrementAndGet();
                worker.close();
            }
            case NONE -> worker.closeGracefully();
            default -> worker.close();
        }
    }

    private void scheduleAsyncWarmup() {
        Thread.ofVirtual().name("gm4java-client-warm").start(() -> {
            if (closed.get() || !permits.tryAcquire()) {
                return;
            }
            try {
                if (closed.get() || idle.size() >= maxWorkers) {
                    return;
                }
                BatchWorker warm = createWorker();
                idle.addLast(warm);
                if (closed.get() && idle.remove(warm)) {
                    discardWorker(warm, RetireReason.NONE);
                }
            } catch (IOException e) {
                LOGGER.debug("Background worker warm-up failed: {}", e.getMessage(), e);
            } finally {
                permits.release();
            }
        });
    }

    private @Nullable BatchWorker borrowOrNull(Duration timeout) {
        try {
            if (!permits.tryAcquire(clampPositiveNanos(timeout), TimeUnit.NANOSECONDS)) {
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        if (closed.get()) {
            permits.release();
            return null;
        }
        try {
            activeCount.incrementAndGet();
            return obtainWorker();
        } catch (IOException e) {
            activeCount.decrementAndGet();
            permits.release();
            return null;
        }
    }

    private boolean acquirePermit() throws InterruptedException {
        if (borrowTimeout.isNegative()) {
            permits.acquire();
            return true;
        }
        return permits.tryAcquire(clampPositiveNanos(borrowTimeout), TimeUnit.NANOSECONDS);
    }

    private static long clampPositiveNanos(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            return 0L;
        }
        return duration.compareTo(MAX_NANOS_DURATION) > 0 ? Long.MAX_VALUE : duration.toNanos();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        BatchWorker worker;
        while ((worker = idle.pollFirst()) != null) {
            allWorkers.remove(worker);
            worker.closeGracefully();
        }
        for (BatchWorker remaining : List.copyOf(allWorkers)) {
            allWorkers.remove(remaining);
            remaining.close();
        }
    }
}
