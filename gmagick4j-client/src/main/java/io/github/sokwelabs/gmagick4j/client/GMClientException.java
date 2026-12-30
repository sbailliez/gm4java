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

import java.util.Objects;

/**
 * Unchecked exception thrown by {@link GMResult#orElseThrow()} when a {@link GMClient} operation fails.
 */
public class GMClientException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient GMResult<?> result;

    /**
     * Creates a new exception wrapping a failure {@link GMResult}.
     *
     * @param message
     *            detail message
     * @param result
     *            the underlying failure result
     */
    public GMClientException(String message, GMResult<?> result) {
        super(Objects.requireNonNull(message, "message"));
        this.result = Objects.requireNonNull(result, "result");
    }

    /**
     * Creates a new exception wrapping a failure {@link GMResult} and cause.
     *
     * @param message
     *            detail message
     * @param result
     *            the underlying failure result
     * @param cause
     *            optional underlying cause
     */
    public GMClientException(String message, GMResult<?> result, @Nullable Throwable cause) {
        super(Objects.requireNonNull(message, "message"), cause);
        this.result = Objects.requireNonNull(result, "result");
    }

    /**
     * Returns the failure {@link GMResult} that triggered this exception.
     *
     * @return the failure result
     */
    public GMResult<?> result() {
        return result;
    }
}
