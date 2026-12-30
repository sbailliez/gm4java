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
package io.github.sokwelabs.gmagick4j.engine.support;

import java.time.Duration;
import java.util.Objects;

/**
 * Snapshot of operational metrics for a {@link PooledGMService} connection pool.
 *
 * @param numActive
 *            number of connections currently borrowed from the pool
 * @param numIdle
 *            number of idle connections currently in the pool
 * @param numWaiters
 *            estimated number of threads waiting to borrow a connection
 * @param createdCount
 *            total number of connections created by the pool
 * @param borrowedCount
 *            total number of connections borrowed from the pool
 * @param returnedCount
 *            total number of connections returned to the pool
 * @param destroyedCount
 *            total number of connections destroyed by the pool
 * @param meanBorrowWaitDuration
 *            mean time threads waited to borrow a connection
 */
public record PoolStats(
        int numActive,
        int numIdle,
        int numWaiters,
        long createdCount,
        long borrowedCount,
        long returnedCount,
        long destroyedCount,
        Duration meanBorrowWaitDuration) {

    /**
     * Validates non-null {@code meanBorrowWaitDuration}.
     */
    public PoolStats {
        Objects.requireNonNull(meanBorrowWaitDuration, "meanBorrowWaitDuration");
    }
}
