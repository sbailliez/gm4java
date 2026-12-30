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
package dev.sokwelabs.gmagick4j.engine;

import org.jspecify.annotations.Nullable;

/**
 * Captures the error returned from GraphicsMagick process.
 *
 * @author Kenneth Xu
 */
public class GMException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Construct a new instance of exception.
     *
     * @param message
     *            the detailed message returned by GraphicsMagick
     */
    public GMException(@Nullable String message) {
        super(message);
    }

    /**
     * Construct a new instance of exception with a cause.
     *
     * @param message
     *            the detailed message returned by GraphicsMagick
     * @param cause
     *            the underlying cause of the error
     */
    public GMException(@Nullable String message, Throwable cause) {
        super(message, cause);
    }
}
