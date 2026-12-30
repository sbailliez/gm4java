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

import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMServiceException;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Implementation of {@link dev.sokwelabs.gmagick4j.engine.GMConnection} that is used by {@link PooledGMService}.
 *
 * @author Kenneth Xu
 */
class PooledGMConnection extends BasicGMConnection {
    private final GMConnectionPool pool;
    private final LongSupplier clockNanos;
    private final long createdNanos;
    private long count;
    private @Nullable Throwable exception;

    PooledGMConnection(GMConnectionPool pool) throws GMServiceException {
        this(pool, System::nanoTime);
    }

    PooledGMConnection(GMConnectionPool pool, LongSupplier clockNanos) throws GMServiceException {
        super(Objects.requireNonNull(pool, "pool").createProcess(), pool.getCommandTimeout(), pool.getMaxOutputChars());
        this.pool = pool;
        this.clockNanos = Objects.requireNonNull(clockNanos, "clockNanos");
        this.createdNanos = clockNanos.getAsLong();
    }

    @Override
    protected String executeFormatted(String formattedLine, Duration effectiveTimeout)
            throws IOException, GMException, GMServiceException {
        if (exception != null) {
            throw new GMServiceException(exception.getMessage(), exception);
        }
        count++;
        try {
            return super.executeFormatted(formattedLine, effectiveTimeout);
        } catch (IOException | GMException e) {
            throw e;
        } catch (GMServiceException | RuntimeException | Error e) {
            exception = e;
            throw e;
        }
    }

    /**
     * Checks whether the underlying GraphicsMagick process responds to a {@code ping} without counting against
     * {@code evictAfterNumberOfUse}.
     *
     * @return {@code true} if the process responded successfully
     */
    boolean ping() {
        try {
            super.executeFormatted(pingCommandLine(), pool.getCommandTimeout());
            return true;
        } catch (Exception e) {
            exception = e;
            return false;
        }
    }

    void closeForPool() {
        if (exception == null && isAlive()) {
            closeGracefully();
        } else {
            close();
        }
    }

    boolean isHealthy() {
        return unhealthyReason() == null;
    }

    void ensureHealthy() throws GMServiceException {
        String reason = unhealthyReason();
        if (reason != null) {
            throw exception != null
                    ? new GMServiceException(reason, exception)
                    : new GMServiceException(reason);
        }
    }

    private @Nullable String unhealthyReason() {
        if (exception != null) {
            return exception.getMessage() != null ? exception.getMessage() : exception.toString();
        }
        if (!isAlive()) {
            return "Underlying GraphicsMagick process is no longer alive.";
        }
        int limit = pool.getEvictAfterNumberOfUse();
        if (limit > 0 && count > limit) {
            return String.format(
                    "Instance is stale, executed %d commands which exceeded the %d limit.", count, limit);
        }
        if (isExpired()) {
            return "Instance exceeded maximum connection lifetime of " + pool.getMaxConnectionLifetime() + ".";
        }
        return null;
    }

    private boolean isExpired() {
        Duration maxLifetime = pool.getMaxConnectionLifetime();
        if (maxLifetime == null || maxLifetime.isZero() || maxLifetime.isNegative()) {
            return false;
        }
        return Duration.ofNanos(clockNanos.getAsLong() - createdNanos).compareTo(maxLifetime) >= 0;
    }
}
