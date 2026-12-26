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
package org.gm4java.engine.support;

import org.gm4java.engine.GMConnection;
import org.gm4java.engine.GMException;
import org.gm4java.engine.GMService;
import org.gm4java.engine.GMServiceException;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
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
    private volatile GMProcessFactory factory;
    private volatile Duration commandTimeout = Duration.ZERO;

    /**
     * Create a new instance of SimpleGMService.
     */
    public SimpleGMService() {
        this(GMProcessFactoryImpl.BUILDER);
    }

    SimpleGMService(GMProcessFactory.Builder builder) {
        this.builder = Objects.requireNonNull(builder, "builder");
        this.factory = builder.buildFactory(DEFAULT_GM_PATH);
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
        this.factory = builder.buildFactory(gmPath);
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
     * {@inheritDoc}
     */
    @Override
    public String execute(String command, String @Nullable ... arguments)
            throws GMException, GMServiceException, IOException {
        try (GMConnection connection = getConnection()) {
            return connection.execute(command, arguments);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(List<String> command) throws GMException, GMServiceException, IOException {
        try (GMConnection connection = getConnection()) {
            return connection.execute(command);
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
            return new BasicGMConnection(factory.getProcess(), commandTimeout);
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }
}
