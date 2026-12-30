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

import java.io.IOException;
import java.util.Map;

/**
 * Internally used factory and builder interface to create and return the GraphicsMagick process running in interactive
 * mode.
 * <p>
 * This was introduced to handle the compatibility change when GraphicsMagick dropped the {@code -safe-mode} option in
 * 1.3.22, and allows exposing future GraphicsMagick feature detection cleanly.
 */
interface GMProcessFactory {

    /**
     * A factory interface for better test isolation.
     */
    @FunctionalInterface
    interface Builder {
        /**
         * Builds a {@link GMProcessFactory} for the given GraphicsMagick executable path. Implementations must be
         * thread safe.
         *
         * @param gmPath
         *            the path to the GraphicsMagick executable
         * @return a configured {@link GMProcessFactory}
         */
        GMProcessFactory buildFactory(String gmPath);

        /**
         * Builds a {@link GMProcessFactory} for the given GraphicsMagick executable path and environment variables.
         *
         * @param gmPath
         *            the path to the GraphicsMagick executable
         * @param environment
         *            environment variables to apply to spawned GraphicsMagick processes
         * @return a configured {@link GMProcessFactory}
         */
        default GMProcessFactory buildFactory(String gmPath, Map<String, String> environment) {
            return buildFactory(gmPath);
        }
    }

    GMVersion getVersion() throws IOException;

    String getGMPath();

    ReaderWriterProcess getProcess() throws IOException;
}
