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
package io.github.sokwelabs.gmagick4j.ffm;

import io.github.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import org.jspecify.annotations.Nullable;

/**
 * Unchecked exception thrown when a {@code libGraphicsMagickWand} operation fails.
 */
public class GMFfmException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final ExceptionType severity;
    private final @Nullable String operation;

    /**
     * Creates a new FFM exception.
     *
     * @param severity
     *            GraphicsMagick exception severity
     * @param message
     *            error description
     * @param operation
     *            failing C operation name, if known
     */
    public GMFfmException(ExceptionType severity, String message, @Nullable String operation) {
        this(severity, message, operation, null);
    }

    /**
     * Creates a new FFM exception with a cause.
     *
     * @param severity
     *            GraphicsMagick exception severity
     * @param message
     *            error description
     * @param operation
     *            failing C operation name, if known
     * @param cause
     *            underlying cause, if any
     */
    public GMFfmException(
            ExceptionType severity, String message, @Nullable String operation, @Nullable Throwable cause) {
        super(formatMessage(severity, message, operation), cause);
        this.severity = severity;
        this.operation = operation;
    }

    /**
     * Returns the GraphicsMagick {@link ExceptionType} reported for this failure.
     *
     * @return exception severity
     */
    public ExceptionType severity() {
        return severity;
    }

    /**
     * Returns the C operation name that failed, if available.
     *
     * @return operation name, or {@code null}
     */
    public @Nullable String operation() {
        return operation;
    }

    private static String formatMessage(ExceptionType severity, String message, @Nullable String operation) {
        if (operation != null && !operation.isEmpty()) {
            return operation + " failed [" + severity + "]: " + message;
        }
        return "[" + severity + "] " + message;
    }
}
