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

/**
 * Thrown when output from a GraphicsMagick command exceeds the configured {@code maxOutputChars} limit.
 */
public class GMOutputLimitExceededException extends GMServiceException {

    private static final long serialVersionUID = 1L;

    private final int maxOutputChars;

    /**
     * Constructs a new exception for the given maximum allowed character count.
     *
     * @param maxOutputChars
     *            the configured maximum buffered output characters
     */
    public GMOutputLimitExceededException(int maxOutputChars) {
        super("GraphicsMagick output exceeded maximum allowed size of " + maxOutputChars + " characters");
        this.maxOutputChars = maxOutputChars;
    }

    /**
     * Returns the configured maximum buffered output character limit that was exceeded.
     *
     * @return the maximum allowed output characters
     */
    public int getMaxOutputChars() {
        return maxOutputChars;
    }
}
