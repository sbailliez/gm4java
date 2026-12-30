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
package io.github.sokwelabs.gmagick4j.engine;

import java.time.Duration;
import java.util.Objects;

/**
 * Zero-dependency callback invoked after each GraphicsMagick command execution completes or fails.
 * <p>
 * Implementations should be fast and non-blocking; any {@link RuntimeException} thrown by a listener is swallowed so
 * telemetry callbacks never break command execution or pool release.
 */
@FunctionalInterface
public interface GMExecutionListener {

    /**
     * Default no-op listener.
     */
    GMExecutionListener NOOP = event -> {
    };

    /**
     * Outcome classification for a command execution.
     */
    enum Outcome {
        /** Command completed successfully. */
        SUCCESS,
        /** GraphicsMagick returned a non-IO error ({@link GMException}). */
        GM_ERROR,
        /** GraphicsMagick reported an IO error ({@link java.io.IOException}). */
        IO_ERROR,
        /** Command exceeded its execution timeout ({@link GMTimeoutException}). */
        TIMEOUT,
        /** Command output exceeded {@code maxOutputChars} ({@link GMOutputLimitExceededException}). */
        OUTPUT_LIMIT_EXCEEDED,
        /** Borrowing a connection or communicating with the process failed. */
        SERVICE_ERROR
    }

    /**
     * Immutable telemetry snapshot for a single GraphicsMagick command execution.
     *
     * @param command
     *            the GraphicsMagick subcommand (for example {@code "convert"} or {@code "identify"})
     * @param borrowWait
     *            time spent waiting to borrow a pooled connection ({@link Duration#ZERO} for non-pooled execution)
     * @param executionDuration
     *            time spent executing the command ({@link Duration#ZERO} if borrowing failed)
     * @param outcome
     *            the classified outcome of the execution
     */
    record ExecutionEvent(String command, Duration borrowWait, Duration executionDuration, Outcome outcome) {

        /**
         * Validates that all event fields are non-null.
         */
        public ExecutionEvent {
            Objects.requireNonNull(command, "command");
            Objects.requireNonNull(borrowWait, "borrowWait");
            Objects.requireNonNull(executionDuration, "executionDuration");
            Objects.requireNonNull(outcome, "outcome");
        }
    }

    /**
     * Called when a GraphicsMagick command execution finishes or fails.
     *
     * @param event
     *            the execution telemetry event
     */
    void onExecution(ExecutionEvent event);
}
