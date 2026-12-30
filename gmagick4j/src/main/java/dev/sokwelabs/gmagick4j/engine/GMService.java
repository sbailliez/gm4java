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

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Defines the GraphicsMagick service interface.
 * <p>
 * Implementations of this interface must ensure all the methods defined in this interface are thread safe.
 *
 * @author Kenneth Xu
 */
public interface GMService extends GMExecutor, AutoCloseable {
    /**
     * Executes the GraphicsMagick command and return the result.
     * <p>
     * This is a convenient method to {@link #getConnection() get the connection},
     * {@link GMConnection#execute(String, String...) execute} the command once and {@link GMConnection#close() close}
     * it. It is functionally equivalent to code below, but actual implementation may optimize this for better
     * efficiency.
     *
     * <pre>{@code
     * try (GMConnection connection = gmService.getConnection()) {
     *     return connection.execute(command, argument1, argument2, ...);
     * }
     * }</pre>
     * <p>
     * This method is thread safe.
     *
     * @param command
     *            the command to be executed
     * @param arguments
     *            arguments of the command.
     * @return the output from GraphicsMagick as the result of executing the command
     * @throws NullPointerException
     *             when command or any argument element is null
     * @throws IOException
     *             when GM encounter IO error executing the command
     * @throws GMException
     *             when GraphicsMagick returns non-IO error executing the command
     * @throws GMServiceException
     *             when there is error communicating with the underlying GraphicsMagick process
     */
    @Override
    String execute(String command, String @Nullable ... arguments)
            throws IOException, GMException, GMServiceException;

    /**
     * Executes the command using the underlying GraphicsMagick process. GraphicsMagick command and its arguments are
     * passed in as a list of strings.
     * <p>
     * This is a convenient method to {@link #getConnection() get the connection}, {@link GMConnection#execute(List)
     * execute} the command once and {@link GMConnection#close() close} it. It is functionally equivalent to code below,
     * but actual implementation may optimize this for better efficiency.
     *
     * <pre>{@code
     * try (GMConnection connection = gmService.getConnection()) {
     *     return connection.execute(command);
     * }
     * }</pre>
     * <p>
     * This method is thread safe.
     *
     * @param command
     *            the command and arguments to be executed
     * @return the output from GraphicsMagick as the result of executing the command
     * @throws NullPointerException
     *             when command or any command element is null
     * @throws IllegalArgumentException
     *             when command is an empty list.
     * @throws IOException
     *             when GM encounter IO error executing the command
     * @throws GMException
     *             when GraphicsMagick returns non-IO error executing the command
     * @throws GMServiceException
     *             when there is error communicating with the underlying GraphicsMagick process
     * @see #execute(String, String...)
     */
    @Override
    String execute(List<String> command) throws IOException, GMException, GMServiceException;

    /**
     * Gets an instance of {@link GMConnection}. Depends on the implementation, the instance can be newly created or
     * from a pool.
     * <p>
     * This method is thread safe.
     *
     * @return an instance of {@linkplain GMConnection}
     * @throws GMServiceException
     *             when communicate error occurs between the physical GraphicsMagick process.
     */
    GMConnection getConnection() throws GMServiceException;

    /**
     * Checks whether this service can communicate with GraphicsMagick.
     * <p>
     * The default implementation executes {@code "ping"} and returns {@code true} if it succeeds.
     *
     * @return {@code true} if the service is healthy
     */
    default boolean isHealthy() {
        try {
            execute("ping");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Releases any resources held by this service (such as pooled GraphicsMagick processes).
     * <p>
     * The default implementation does nothing.
     */
    @Override
    default void close() {
    }

    /**
     * Locates the GraphicsMagick ({@code gm}) executable without spawning a subprocess.
     * <p>
     * Searches {@code PATH}, followed by standard Unix installation directories ({@code /opt/homebrew/bin/gm},
     * {@code /usr/local/bin/gm}, {@code /usr/bin/gm}, {@code /opt/local/bin/gm}) on non-Windows platforms.
     *
     * @return the resolved executable path, or {@link Optional#empty()} if not found
     */
    static Optional<Path> findExecutable() {
        return GMExecutableFinder.findExecutable(List.of());
    }

    /**
     * Locates the GraphicsMagick ({@code gm}) executable without spawning a subprocess, checking
     * {@code extraCandidates} first before falling back to {@code PATH} and standard Unix installation directories.
     * <p>
     * Each extra candidate may be an executable file path, a directory containing {@code gm} (or {@code gm.exe} on
     * Windows), or a bare executable name resolved against {@code PATH}. Blank, missing, or non-executable candidates
     * are skipped.
     *
     * @param extraCandidates
     *            additional candidate paths, directories, or executable names to check first
     * @return the resolved executable path, or {@link Optional#empty()} if not found
     * @throws NullPointerException
     *             if {@code extraCandidates} or any element is null
     */
    static Optional<Path> findExecutable(String... extraCandidates) {
        Objects.requireNonNull(extraCandidates, "extraCandidates");
        return GMExecutableFinder.findExecutable(Arrays.asList(extraCandidates));
    }

    /**
     * Locates the GraphicsMagick ({@code gm}) executable without spawning a subprocess, checking
     * {@code extraCandidates} first before falling back to {@code PATH} and standard Unix installation directories.
     * <p>
     * Each extra candidate may be an executable file path, a directory containing {@code gm} (or {@code gm.exe} on
     * Windows), or a bare executable name resolved against {@code PATH}. Blank, missing, or non-executable candidates
     * are skipped.
     *
     * @param extraCandidates
     *            additional candidate paths, directories, or executable names to check first
     * @return the resolved executable path, or {@link Optional#empty()} if not found
     * @throws NullPointerException
     *             if {@code extraCandidates} or any element is null
     */
    static Optional<Path> findExecutable(List<String> extraCandidates) {
        return GMExecutableFinder.findExecutable(extraCandidates);
    }
}
