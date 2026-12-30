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

import dev.sokwelabs.gmagick4j.engine.GMConnection;
import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMExecutionListener;
import dev.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome;
import dev.sokwelabs.gmagick4j.engine.GMService;
import dev.sokwelabs.gmagick4j.engine.GMServiceException;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Implementation of {@link GMService} that creates a new GraphicsMagick process every time {@link #getConnection()} is
 * called.
 *
 * @author Kenneth Xu
 */
public class SimpleGMService implements GMService {
    /**
     * Default path to GraphicsMagick executable is simply "gm".
     */
    public static final String DEFAULT_GM_PATH = Constants.DEFAULT_GM_PATH;

    private final GMProcessFactory.Builder builder;
    private final Object configLock = new Object();
    private volatile GMProcessFactory factory;
    private volatile Map<String, String> environment = Map.of();
    private volatile Duration commandTimeout = Duration.ZERO;
    private volatile int maxOutputChars;
    private volatile GMExecutionListener executionListener = GMExecutionListener.NOOP;

    /**
     * Create a new instance of SimpleGMService.
     */
    public SimpleGMService() {
        this(GMProcessFactoryImpl.BUILDER);
    }

    SimpleGMService(GMProcessFactory.Builder builder) {
        this.builder = Objects.requireNonNull(builder, "builder");
        this.factory = builder.buildFactory(DEFAULT_GM_PATH, environment);
    }

    /**
     * Gets the path to GraphicsMagick executable set by {@link #setGMPath(String)} or {@link #DEFAULT_GM_PATH} if it
     * was not explicitly set.
     *
     * @return the path to GraphicsMagick executable
     */
    public String getGMPath() {
        return factory.getGMPath();
    }

    /**
     * Sets the path to GraphicsMagick executable.
     *
     * @param gmPath
     *            the path to GraphicsMagick executable
     */
    public void setGMPath(String gmPath) {
        Objects.requireNonNull(gmPath, "gmPath");
        synchronized (configLock) {
            this.factory = builder.buildFactory(gmPath, this.environment);
        }
    }

    /**
     * Sets the path to GraphicsMagick executable.
     *
     * @param gmPath
     *            the path to GraphicsMagick executable
     */
    public void setGMPath(Path gmPath) {
        setGMPath(Objects.requireNonNull(gmPath, "gmPath").toString());
    }

    /**
     * Returns the detected version string of the configured GraphicsMagick executable (for example {@code "1.3.49"}).
     *
     * @return the detected GraphicsMagick version
     * @throws GMServiceException
     *             if detecting the GraphicsMagick version fails
     */
    public String getGraphicsMagickVersion() throws GMServiceException {
        try {
            return factory.getVersion().toString();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    /**
     * Returns an immutable copy of the extra environment variables passed to GraphicsMagick processes.
     *
     * @return extra environment variables
     */
    public Map<String, String> getEnvironment() {
        return environment;
    }

    /**
     * Replaces the extra environment variables passed to GraphicsMagick processes.
     *
     * @param environment
     *            environment variables to set
     */
    public void setEnvironment(Map<String, String> environment) {
        Objects.requireNonNull(environment, "environment");
        synchronized (configLock) {
            Map<String, String> copy = Map.copyOf(environment);
            this.environment = copy;
            this.factory = builder.buildFactory(this.factory.getGMPath(), copy);
        }
    }

    /**
     * Adds or updates a single environment variable passed to GraphicsMagick processes.
     *
     * @param name
     *            environment variable name
     * @param value
     *            environment variable value
     */
    public void putEnvironment(String name, String value) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
        synchronized (configLock) {
            Map<String, String> updated = new LinkedHashMap<>(this.environment);
            updated.put(name, value);
            Map<String, String> copy = Map.copyOf(updated);
            this.environment = copy;
            this.factory = builder.buildFactory(this.factory.getGMPath(), copy);
        }
    }

    /**
     * Gets the maximum duration a single GraphicsMagick command may execute before its process is destroyed.
     * A zero or negative duration disables command timeouts.
     *
     * @return command execution timeout duration
     */
    public Duration getCommandTimeout() {
        return commandTimeout;
    }

    /**
     * Sets the maximum duration a single GraphicsMagick command may execute before its process is destroyed.
     * A zero or negative duration disables command timeouts.
     *
     * @param commandTimeout
     *            command execution timeout duration
     */
    public void setCommandTimeout(Duration commandTimeout) {
        this.commandTimeout = Objects.requireNonNull(commandTimeout, "commandTimeout");
    }

    /**
     * Gets the maximum number of output characters buffered from a single GraphicsMagick command.
     * Zero means unlimited.
     *
     * @return maximum buffered output characters, or {@code 0} if unlimited
     */
    public int getMaxOutputChars() {
        return maxOutputChars;
    }

    /**
     * Sets the maximum number of output characters buffered from a single GraphicsMagick command.
     * Zero disables the limit.
     *
     * @param maxOutputChars
     *            maximum buffered output characters (must not be negative)
     */
    public void setMaxOutputChars(int maxOutputChars) {
        if (maxOutputChars < 0) {
            throw new IllegalArgumentException("maxOutputChars must not be negative");
        }
        this.maxOutputChars = maxOutputChars;
    }

    /**
     * Gets the execution listener invoked after each GraphicsMagick command completes or fails.
     *
     * @return the configured {@link GMExecutionListener}
     */
    public GMExecutionListener getExecutionListener() {
        return executionListener;
    }

    /**
     * Sets the execution listener invoked after each GraphicsMagick command completes or fails.
     *
     * @param executionListener
     *            the listener to set (defaults to {@link GMExecutionListener#NOOP})
     */
    public void setExecutionListener(GMExecutionListener executionListener) {
        this.executionListener = Objects.requireNonNull(executionListener, "executionListener");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(String command, String @Nullable ... arguments)
            throws GMException, GMServiceException, IOException {
        return executeWithListener(
                ExecutionSupport.extractSubcommand(command),
                connection -> connection.execute(command, arguments));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(List<String> command) throws GMException, GMServiceException, IOException {
        return executeWithListener(
                ExecutionSupport.extractSubcommand(command),
                connection -> connection.execute(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(List<String> command, Duration timeout)
            throws GMException, GMServiceException, IOException {
        Objects.requireNonNull(timeout, "timeout");
        return executeWithListener(
                ExecutionSupport.extractSubcommand(command),
                connection -> connection.execute(command, timeout));
    }

    @FunctionalInterface
    private interface ConnectionOperation {
        String run(GMConnection connection) throws IOException, GMException, GMServiceException;
    }

    private String executeWithListener(String subcommand, ConnectionOperation operation)
            throws IOException, GMException, GMServiceException {
        GMExecutionListener listener = executionListener;
        if (GMExecutionListener.NOOP.equals(listener)) {
            try (GMConnection connection = getConnection()) {
                return operation.run(connection);
            }
        }
        long execStart = System.nanoTime();
        Outcome outcome = Outcome.SUCCESS;
        try (GMConnection connection = getConnection()) {
            return operation.run(connection);
        } catch (Throwable t) {
            outcome = ExecutionSupport.classify(t);
            throw t;
        } finally {
            ExecutionSupport.notify(
                    listener, subcommand, Duration.ZERO, Duration.ofNanos(System.nanoTime() - execStart), outcome);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This implementation creates a new instance.
     */
    @Override
    public GMConnection getConnection() throws GMServiceException {
        try {
            return new BasicGMConnection(factory.getProcess(), commandTimeout, maxOutputChars);
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }
}
