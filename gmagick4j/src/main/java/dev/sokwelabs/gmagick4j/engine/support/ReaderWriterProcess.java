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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;
import java.util.Map;

/**
 * An abstraction for a connected process with reader and writer.
 * <p>
 * This is to isolate parts that are hard to test.
 *
 * @author Ken
 */
interface ReaderWriterProcess {
    /**
     * A factory interface for better test isolation.
     */
    @FunctionalInterface
    interface Factory {
        /**
         * Starts a new connected process for the given command. Implementations must be thread safe.
         *
         * @param command
         *            the command and arguments to execute
         * @return the connected process
         * @throws IOException
         *             if the process cannot be started
         */
        ReaderWriterProcess getProcess(String... command) throws IOException;

        /**
         * Starts a new connected process with the given environment variables and batch sentinel tokens.
         *
         * @param environment
         *            extra environment variables to set for the child process
         * @param passSentinel
         *            token emitted by GraphicsMagick on command success
         * @param failSentinel
         *            token emitted by GraphicsMagick on command failure
         * @param command
         *            the command and arguments to execute
         * @return the connected process
         * @throws IOException
         *             if the process cannot be started
         */
        default ReaderWriterProcess getProcess(
                Map<String, String> environment,
                String passSentinel,
                String failSentinel,
                String... command) throws IOException {
            return getProcess(command);
        }
    }

    Writer getWriter();

    BufferedReader getReader();

    String getPassSentinel();

    String getFailSentinel();

    boolean isAlive();

    void destroy();
}
