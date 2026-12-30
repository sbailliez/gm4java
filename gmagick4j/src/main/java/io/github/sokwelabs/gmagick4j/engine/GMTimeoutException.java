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
 * Thrown when a GraphicsMagick command exceeds its configured execution timeout and its process is terminated.
 */
public class GMTimeoutException extends GMServiceException {

    private static final long serialVersionUID = 1L;

    private final Duration timeout;

    /**
     * Constructs a new timeout exception for the given timeout duration.
     *
     * @param timeout
     *            the timeout duration that was exceeded
     */
    public GMTimeoutException(Duration timeout) {
        super("GraphicsMagick command timed out after " + Objects.requireNonNull(timeout, "timeout"));
        this.timeout = timeout;
    }

    /**
     * Constructs a new timeout exception for the given timeout duration and underlying cause.
     *
     * @param timeout
     *            the timeout duration that was exceeded
     * @param cause
     *            the underlying cause captured while terminating the timed-out command
     */
    public GMTimeoutException(Duration timeout, Throwable cause) {
        super("GraphicsMagick command timed out after " + Objects.requireNonNull(timeout, "timeout"),
                Objects.requireNonNull(cause, "cause"));
        this.timeout = timeout;
    }

    /**
     * Returns the timeout duration that was exceeded.
     *
     * @return the exceeded timeout duration
     */
    public Duration getTimeout() {
        return timeout;
    }
}
