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

import org.apache.commons.pool2.BasePooledObjectFactory;
import org.apache.commons.pool2.PooledObject;
import org.apache.commons.pool2.impl.DefaultPooledObject;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.gm4java.engine.GMServiceException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Manages a pool of GraphicsMagick instances represented by {@link PooledGMConnection}. The implementation builds upon
 * {@link GenericObjectPool} from <a href="https://commons.apache.org/proper/commons-pool/">Apache Commons Pool 2</a>.
 *
 * @author Kenneth Xu
 */
class GMConnectionPool extends GenericObjectPool<PooledGMConnection> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GMConnectionPool.class);

    private volatile GMProcessFactory.Builder builder;
    private volatile GMProcessFactory gmFactory;
    private volatile Map<String, String> environment;
    private volatile int evictAfterNumberOfUse;
    private volatile Duration commandTimeout;
    private volatile Duration maxConnectionLifetime;
    private volatile int maxOutputChars;

    /**
     * Construct a new instance of {@linkplain GMConnectionPool}.
     *
     * @param config
     *            the pool configuration
     */
    GMConnectionPool(GMConnectionPoolConfig config) {
        this(new Factory(), config);
    }

    private GMConnectionPool(Factory factory, GMConnectionPoolConfig config) {
        super(factory, toPool2Config(config));
        factory.pool = this;
        this.evictAfterNumberOfUse = config.getEvictAfterNumberOfUse();
        this.commandTimeout = config.getCommandTimeout();
        this.maxConnectionLifetime = config.getMaxConnectionLifetime();
        this.maxOutputChars = config.getMaxOutputChars();
        this.environment = config.getEnvironment();
        this.builder = GMProcessFactoryImpl.BUILDER;
        this.gmFactory = builder.buildFactory(config.getGMPath(), environment);
    }

    private static GenericObjectPoolConfig<PooledGMConnection> toPool2Config(GMConnectionPoolConfig config) {
        Objects.requireNonNull(config, "config");
        return config.toPool2Config();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Ensures that no checked exception other than {@link GMServiceException} is thrown.
     */
    @Override
    public PooledGMConnection borrowObject() throws GMServiceException {
        try {
            return super.borrowObject();
        } catch (GMServiceException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    /**
     * Releases a borrowed connection back to the pool, invalidating it if it is unhealthy so that callers do not have
     * their original exception masked by passivation checks.
     *
     * @param connection
     *            the connection to release
     */
    void releaseObject(PooledGMConnection connection) {
        if (!connection.isHealthy()) {
            try {
                super.invalidateObject(connection);
            } catch (Exception e) {
                LOGGER.debug("Failed to invalidate unhealthy GMConnection: {}", e.getMessage(), e);
            }
            return;
        }
        try {
            super.returnObject(connection);
        } catch (Exception e) {
            LOGGER.debug("Failed to return GMConnection to pool: {}", e.getMessage(), e);
        }
    }

    void preparePoolSafely() throws GMServiceException {
        try {
            gmFactory.getVersion();
            super.preparePool();
        } catch (RuntimeException e) {
            if (e.getCause() instanceof IOException io) {
                throw new GMServiceException(io.getMessage(), io);
            }
            throw e;
        } catch (Exception e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    GMVersion getGraphicsMagickVersion() throws GMServiceException {
        try {
            return gmFactory.getVersion();
        } catch (RuntimeException e) {
            if (e.getCause() instanceof IOException io) {
                throw new GMServiceException(io.getMessage(), io);
            }
            throw e;
        }
    }

    PoolStats getPoolStats() {
        return new PoolStats(
                getNumActive(),
                getNumIdle(),
                getNumWaiters(),
                getCreatedCount(),
                getBorrowedCount(),
                getReturnedCount(),
                getDestroyedCount(),
                getMeanBorrowWaitDuration());
    }

    /**
     * Gets the path to GraphicsMagick executable set by {@link #setGMPath(String)} or
     * {@link GMConnectionPoolConfig#DEFAULT_GM_PATH} if it was not explicitly set.
     *
     * @return the path to GraphicsMagick executable
     */
    public String getGMPath() {
        return gmFactory.getGMPath();
    }

    /**
     * Sets the path to GraphicsMagick executable.
     *
     * @param gmPath
     *            the path to GraphicsMagick executable
     */
    public void setGMPath(String gmPath) {
        Objects.requireNonNull(gmPath, "gmPath");
        this.gmFactory = builder.buildFactory(gmPath, environment);
    }

    /**
     * Gets the value set by {@link #setEvictAfterNumberOfUse(int)}.
     *
     * @return the max number of commands before eviction
     */
    public int getEvictAfterNumberOfUse() {
        return evictAfterNumberOfUse;
    }

    /**
     * Sets the number of times a GraphicsMagick process can be used to execute commands before it gets evicted and
     * destroyed. A non-positive value disables this feature.
     *
     * @param evictAfterNumberOfUse
     *            the max number of commands before eviction
     */
    public void setEvictAfterNumberOfUse(int evictAfterNumberOfUse) {
        this.evictAfterNumberOfUse = evictAfterNumberOfUse;
    }

    Duration getCommandTimeout() {
        return commandTimeout;
    }

    void setCommandTimeout(Duration commandTimeout) {
        this.commandTimeout = Objects.requireNonNull(commandTimeout, "commandTimeout");
    }

    Duration getMaxConnectionLifetime() {
        return maxConnectionLifetime;
    }

    void setMaxConnectionLifetime(Duration maxConnectionLifetime) {
        this.maxConnectionLifetime = Objects.requireNonNull(maxConnectionLifetime, "maxConnectionLifetime");
    }

    int getMaxOutputChars() {
        return maxOutputChars;
    }

    void setMaxOutputChars(int maxOutputChars) {
        if (maxOutputChars < 0) {
            throw new IllegalArgumentException("maxOutputChars must not be negative");
        }
        this.maxOutputChars = maxOutputChars;
    }

    Map<String, String> getEnvironment() {
        return environment;
    }

    void setProcessFactoryBuilder(GMProcessFactory.Builder builder) {
        this.builder = Objects.requireNonNull(builder, "builder");
        this.gmFactory = builder.buildFactory(gmFactory.getGMPath(), environment);
    }

    ReaderWriterProcess createProcess() throws GMServiceException {
        try {
            return gmFactory.getProcess();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private static final class Factory extends BasePooledObjectFactory<PooledGMConnection> {

        private @Nullable GMConnectionPool pool;

        @Override
        public PooledGMConnection create() throws GMServiceException {
            return new PooledGMConnection(Objects.requireNonNull(pool, "pool"));
        }

        @Override
        public PooledObject<PooledGMConnection> wrap(PooledGMConnection connection) {
            return new DefaultPooledObject<>(connection);
        }

        @Override
        public void destroyObject(PooledObject<PooledGMConnection> pooledObject) {
            pooledObject.getObject().close();
        }

        @Override
        public boolean validateObject(PooledObject<PooledGMConnection> pooledObject) {
            PooledGMConnection connection = pooledObject.getObject();
            return connection.isHealthy() && connection.ping();
        }

        @Override
        public void activateObject(PooledObject<PooledGMConnection> pooledObject) throws GMServiceException {
            pooledObject.getObject().ensureHealthy();
        }

        @Override
        public void passivateObject(PooledObject<PooledGMConnection> pooledObject) throws GMServiceException {
            pooledObject.getObject().ensureHealthy();
        }
    }
}
