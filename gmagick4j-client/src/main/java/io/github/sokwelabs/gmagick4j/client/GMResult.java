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

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Sealed outcome type for {@link GMClient} operations enabling exhaustive pattern matching in Java 25.
 *
 * @param <T>
 *            success value type
 */
public sealed interface GMResult<T>
        permits GMResult.Ok, GMResult.InvalidImage, GMResult.TimedOut, GMResult.ResourceLimitExceeded, GMResult.Failed {

    /**
     * Successful result carrying {@code value}.
     *
     * @param value
     *            the operation output
     * @param <T>
     *            value type
     */
    record Ok<T>(T value) implements GMResult<T> {
        /** Validates non-null {@code value}. */
        public Ok {
            Objects.requireNonNull(value, "value");
        }
    }

    /**
     * Input image was rejected by magic-byte sniffing, missing, unreadable, or corrupt.
     *
     * @param message
     *            failure description
     * @param cause
     *            optional underlying cause
     * @param <T>
     *            value type
     */
    record InvalidImage<T>(String message, @Nullable Throwable cause) implements GMResult<T> {
        /** Validates non-null {@code message}. */
        public InvalidImage {
            Objects.requireNonNull(message, "message");
        }
    }

    /**
     * Execution exceeded its configured timeout.
     *
     * @param timeout
     *            the timeout that elapsed
     * @param message
     *            failure description
     * @param <T>
     *            value type
     */
    record TimedOut<T>(Duration timeout, String message) implements GMResult<T> {
        /** Validates non-null fields. */
        public TimedOut {
            Objects.requireNonNull(timeout, "timeout");
            Objects.requireNonNull(message, "message");
        }
    }

    /**
     * Execution exceeded an output or resource limit.
     *
     * @param message
     *            failure description
     * @param <T>
     *            value type
     */
    record ResourceLimitExceeded<T>(String message) implements GMResult<T> {
        /** Validates non-null {@code message}. */
        public ResourceLimitExceeded {
            Objects.requireNonNull(message, "message");
        }
    }

    /**
     * Execution failed due to a GraphicsMagick error, pool error, or closed client.
     *
     * @param message
     *            failure description
     * @param cause
     *            optional underlying cause
     * @param <T>
     *            value type
     */
    record Failed<T>(String message, @Nullable Throwable cause) implements GMResult<T> {
        /** Validates non-null {@code message}. */
        public Failed {
            Objects.requireNonNull(message, "message");
        }
    }

    /**
     * Returns whether this result represents success ({@link Ok}).
     *
     * @return {@code true} if {@link Ok}
     */
    default boolean isOk() {
        return this instanceof Ok<T>;
    }

    /**
     * Returns the success value if present.
     *
     * @return optional containing the value for {@link Ok}, otherwise empty
     */
    default Optional<T> valueOpt() {
        return this instanceof Ok<T>(T value) ? Optional.of(value) : Optional.empty();
    }

    /**
     * Returns the success value or throws {@link GMClientException} describing the failure.
     *
     * @return the success value
     */
    default T orElseThrow() {
        return switch (this) {
            case Ok<T>(T value) -> value;
            case InvalidImage<T>(String msg, Throwable cause) -> throw new GMClientException(msg, this, cause);
            case TimedOut<T>(Duration ignored, String msg) -> throw new GMClientException(msg, this);
            case ResourceLimitExceeded<T>(String msg) -> throw new GMClientException(msg, this);
            case Failed<T>(String msg, Throwable cause) -> throw new GMClientException(msg, this, cause);
        };
    }
}
