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
package io.github.sokwelabs.gmagick4j.client;

import java.time.Duration;
import java.util.Objects;

/**
 * Zero-dependency callback invoked after each {@link GMClient} operation finishes or fails.
 * <p>
 * Implementations should be fast and non-blocking; any {@link RuntimeException} thrown by a listener is swallowed so
 * telemetry callbacks never disrupt image operations.
 */
@FunctionalInterface
public interface ClientExecutionListener {

    /**
     * Default no-op listener.
     */
    ClientExecutionListener NOOP = event -> {
    };

    /**
     * Execution path used by a {@link GMClient} operation.
     */
    enum Lane {
        /** Fast-lane batch pool (typically {@code identify}). */
        FAST,
        /** Slow-lane batch pool (transforms and pipelines). */
        SLOW,
        /** Zero-temp-file streaming pipe execution. */
        STREAMING
    }

    /**
     * Immutable telemetry snapshot for a single {@link GMClient} operation.
     *
     * @param lane
     *            execution lane
     * @param operation
     *            logical operation name (for example {@code "identify"}, {@code "transform"}, {@code "pipeline"})
     * @param duration
     *            elapsed wall-clock duration
     * @param result
     *            the operation outcome
     */
    record ExecutionEvent(Lane lane, String operation, Duration duration, GMResult<?> result) {

        /** Validates non-null event fields. */
        public ExecutionEvent {
            Objects.requireNonNull(lane, "lane");
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(duration, "duration");
            Objects.requireNonNull(result, "result");
        }
    }

    /**
     * Called when a {@link GMClient} operation completes or fails.
     *
     * @param event
     *            telemetry event
     */
    void onExecution(ExecutionEvent event);
}
