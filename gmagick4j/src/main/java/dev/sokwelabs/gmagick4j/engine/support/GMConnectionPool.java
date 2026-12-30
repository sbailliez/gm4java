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

import dev.sokwelabs.gmagick4j.engine.GMExecutionListener;
import dev.sokwelabs.gmagick4j.engine.GMServiceException;
import org.apache.commons.pool2.BasePooledObjectFactory;
import org.apache.commons.pool2.PooledObject;
import org.apache.commons.pool2.impl.DefaultPooledObject;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Manages a pool of GraphicsMagick instances represented by {@link PooledGMConnection}. The implementation builds upon
 * {@link GenericObjectPool} from <a href="https://commons.apache.org/proper/commons-pool/">Apache Commons Pool 2</a>.
 *
 * @author Kenneth Xu
 */
class GMConnectionPool extends GenericObjectPool<PooledGMConnection> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GMConnectionPool.class);

    private final Object factoryLock = new Object();
    private volatile GMProcessFactory.Builder builder;
    private volatile GMProcessFactory gmFactory;
    private final Map<String, String> environment;
    private final Duration commandTimeout;
    private final Duration maxConnectionLifetime;
    private final int maxOutputChars;
    private final GMExecutionListener executionListener;
    private volatile int evictAfterNumberOfUse;

    /**
     * Construct a new instance of {@linkplain GMConnectionPool}.
     *
     * @param config
     *            the pool configuration
     */
    GMConnectionPool(GMConnectionPoolConfig config) {
        this(new Factory(), Objects.requireNonNull(config, "config"));
    }

    private GMConnectionPool(Factory factory, GMConnectionPoolConfig config) {
        super(factory, withoutEvictor(config.toPool2Config()));
        this.evictAfterNumberOfUse = config.getEvictAfterNumberOfUse();
        this.commandTimeout = config.getCommandTimeout();
        this.maxConnectionLifetime = config.getMaxConnectionLifetime();
        this.maxOutputChars = config.getMaxOutputChars();
        this.executionListener = config.getExecutionListener();
        this.environment = config.getEnvironment();
        this.builder = GMProcessFactoryImpl.BUILDER;
        this.gmFactory = builder.buildFactory(config.getGMPath(), environment);
        factory.pool = this;
        // Start the background evictor only after all fields are fully initialized (avoids premature this-escape).
        setDurationBetweenEvictionRuns(GMConnectionPoolConfig.clampToMillisRange(config.getTimeBetweenEvictionRuns()));
    }

    private static GenericObjectPoolConfig<PooledGMConnection> withoutEvictor(
            GenericObjectPoolConfig<PooledGMConnection> poolConfig) {
        poolConfig.setTimeBetweenEvictionRuns(Duration.ofMillis(-1));
        return poolConfig;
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
        } catch (GMServiceException e) {
            throw e;
        } catch (NoSuchElementException e) {
            if (e.getCause() instanceof GMServiceException gmse) {
                throw gmse;
            }
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GMServiceException(e.getMessage(), e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    /**
     * Returns a borrowed connection back to the pool.
     * <p>
     * Commons Pool 2's {@link #returnObject(Object)} safely handles passivation/validation failures on unhealthy
     * connections without masking the caller's exception, destroys the unhealthy connection, avoids eagerly forking
     * idle replacements when no threads are waiting, and still wakes blocked waiters even when {@code maxIdle == 0}.
     *
     * @param connection
     *            the connection to release
     */
    void releaseObject(PooledGMConnection connection) {
        try {
            super.returnObject(connection);
        } catch (Exception e) {
            LOGGER.debug("Failed to return GMConnection to pool: {}", e.getMessage(), e);
        }
    }

    void preparePoolSafely() throws GMServiceException {
        if (isClosed()) {
            throw new IllegalStateException("Pool not open");
        }
        try {
            gmFactory.getVersion();
            super.preparePool();
        } catch (GMServiceException e) {
            throw e;
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GMServiceException(e.getMessage(), e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    GMVersion getGraphicsMagickVersion() throws GMServiceException {
        try {
            return gmFactory.getVersion();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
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
     * Sets the path to GraphicsMagick executable and clears idle connections created with the previous path.
     *
     * @param gmPath
     *            the path to GraphicsMagick executable
     */
    public void setGMPath(String gmPath) {
        Objects.requireNonNull(gmPath, "gmPath");
        synchronized (factoryLock) {
            this.gmFactory = builder.buildFactory(gmPath, environment);
            clear();
        }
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

    Duration getMaxConnectionLifetime() {
        return maxConnectionLifetime;
    }

    int getMaxOutputChars() {
        return maxOutputChars;
    }

    GMExecutionListener getExecutionListener() {
        return executionListener;
    }

    void setProcessFactoryBuilder(GMProcessFactory.Builder builder) {
        Objects.requireNonNull(builder, "builder");
        synchronized (factoryLock) {
            this.builder = builder;
            this.gmFactory = builder.buildFactory(gmFactory.getGMPath(), environment);
        }
    }

    ReaderWriterProcess createProcess() throws GMServiceException {
        try {
            return gmFactory.getProcess();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private static final class Factory extends BasePooledObjectFactory<PooledGMConnection> {

        private volatile @Nullable GMConnectionPool pool;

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
            pooledObject.getObject().closeForPool();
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
