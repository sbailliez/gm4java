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
import java.lang.ref.Cleaner;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A {@link GMService} that manages and uses a pool of GraphicsMagick instances. This implementation uses
 * {@link org.apache.commons.pool2.impl.GenericObjectPool} from
 * <a href="https://commons.apache.org/proper/commons-pool/">Apache Commons Pool 2</a>.
 *
 * @author Kenneth Xu
 */
public class PooledGMService implements GMService {
    private static final Cleaner WRAPPER_CLEANER = Cleaner.create();

    private final GMConnectionPool pool;

    /**
     * Construct a new instance of {@linkplain PooledGMService} with given pool configuration.
     *
     * @param config
     *            configuration of the GraphicsMagick process pool
     */
    public PooledGMService(GMConnectionPoolConfig config) {
        this.pool = new GMConnectionPool(config);
    }

    PooledGMService(GMConnectionPool pool) {
        this.pool = pool;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(String command, String @Nullable ... arguments)
            throws IOException, GMException, GMServiceException {
        return executeWithListener(
                ExecutionSupport.extractSubcommand(command),
                connection -> connection.execute(command, arguments));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(List<String> command) throws IOException, GMException, GMServiceException {
        return executeWithListener(
                ExecutionSupport.extractSubcommand(command),
                connection -> connection.execute(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String execute(List<String> command, Duration timeout)
            throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(timeout, "timeout");
        return executeWithListener(
                ExecutionSupport.extractSubcommand(command),
                connection -> connection.execute(command, timeout));
    }

    @FunctionalInterface
    private interface ConnectionOperation {
        String run(PooledGMConnection connection) throws IOException, GMException, GMServiceException;
    }

    private String executeWithListener(String subcommand, ConnectionOperation operation)
            throws IOException, GMException, GMServiceException {
        GMExecutionListener listener = pool.getExecutionListener();
        if (GMExecutionListener.NOOP.equals(listener)) {
            PooledGMConnection connection = pool.borrowObject();
            try {
                return operation.run(connection);
            } finally {
                pool.releaseObject(connection);
            }
        }
        long borrowStart = System.nanoTime();
        PooledGMConnection connection;
        try {
            connection = pool.borrowObject();
        } catch (Throwable t) {
            Duration borrowWait = Duration.ofNanos(System.nanoTime() - borrowStart);
            ExecutionSupport.notify(listener, subcommand, borrowWait, Duration.ZERO, ExecutionSupport.classify(t));
            throw t;
        }
        long execStart = System.nanoTime();
        Duration borrowWait = Duration.ofNanos(execStart - borrowStart);
        Outcome outcome = Outcome.SUCCESS;
        try {
            return operation.run(connection);
        } catch (Throwable t) {
            outcome = ExecutionSupport.classify(t);
            throw t;
        } finally {
            Duration execDuration = Duration.ofNanos(System.nanoTime() - execStart);
            pool.releaseObject(connection);
            ExecutionSupport.notify(listener, subcommand, borrowWait, execDuration, outcome);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This implementation returns an instance from pool.
     */
    @Override
    public GMConnection getConnection() throws GMServiceException {
        return new ConnectionWrapper(pool);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Uses a lightweight {@code ping} that does not count against {@code evictAfterNumberOfUse}.
     */
    @Override
    public boolean isHealthy() {
        try {
            PooledGMConnection connection = pool.borrowObject();
            try {
                return connection.ping();
            } finally {
                pool.releaseObject(connection);
            }
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Eagerly detects the installed GraphicsMagick version and populates the pool up to {@code minIdle}.
     *
     * @throws GMServiceException
     *             if detecting GraphicsMagick or starting idle processes fails
     */
    public void preparePool() throws GMServiceException {
        pool.preparePoolSafely();
    }

    /**
     * Returns the detected version string of the configured GraphicsMagick executable (for example {@code "1.3.49"}).
     *
     * @return the detected GraphicsMagick version
     * @throws GMServiceException
     *             if detecting the GraphicsMagick version fails
     */
    public String getGraphicsMagickVersion() throws GMServiceException {
        return pool.getGraphicsMagickVersion().toString();
    }

    /**
     * Returns a snapshot of operational pool metrics.
     *
     * @return the current {@link PoolStats}
     */
    public PoolStats getPoolStats() {
        return pool.getPoolStats();
    }

    /**
     * Returns the number of connections currently borrowed from the pool.
     *
     * @return the number of active connections
     */
    public int getNumActive() {
        return pool.getNumActive();
    }

    /**
     * Returns the number of idle connections currently in the pool.
     *
     * @return the number of idle connections
     */
    public int getNumIdle() {
        return pool.getNumIdle();
    }

    /**
     * Returns an estimate of the number of threads currently waiting to borrow a connection.
     *
     * @return the estimated number of waiting threads
     */
    public int getNumWaiters() {
        return pool.getNumWaiters();
    }

    /**
     * Closes the underlying connection pool, terminates idle GraphicsMagick processes, and stops any background
     * eviction thread.
     */
    @Override
    public void close() {
        pool.close();
    }

    void setProcessFactoryBuilder(GMProcessFactory.Builder builder) {
        pool.setProcessFactoryBuilder(builder);
    }

    private static final class ConnectionWrapper implements GMConnection {
        private final GMConnectionPool pool;
        private final Object lock = new Object();
        private final AtomicReference<@Nullable PooledGMConnection> real;
        private final Cleaner.Cleanable cleanable;

        private ConnectionWrapper(GMConnectionPool pool) throws GMServiceException {
            this.pool = pool;
            AtomicReference<@Nullable PooledGMConnection> ref = new AtomicReference<>(pool.borrowObject());
            this.real = ref;
            // Reclaim leaked connections on GC so unclosed wrappers cannot pin pool slots and OS processes forever.
            this.cleanable = WRAPPER_CLEANER.register(this, () -> {
                PooledGMConnection leaked = ref.getAndSet(null);
                if (leaked != null) {
                    Thread.ofVirtual().name("gmagick4j-leak-reclaim").start(() -> pool.releaseObject(leaked));
                }
            });
        }

        @Override
        public String execute(String command, String @Nullable ... arguments)
                throws IOException, GMException, GMServiceException {
            return executeWrapped(
                    ExecutionSupport.extractSubcommand(command),
                    conn -> conn.execute(command, arguments));
        }

        @Override
        public String execute(List<String> command) throws IOException, GMException, GMServiceException {
            return executeWrapped(
                    ExecutionSupport.extractSubcommand(command),
                    conn -> conn.execute(command));
        }

        @Override
        public String execute(List<String> command, Duration timeout)
                throws IOException, GMException, GMServiceException {
            Objects.requireNonNull(timeout, "timeout");
            return executeWrapped(
                    ExecutionSupport.extractSubcommand(command),
                    conn -> conn.execute(command, timeout));
        }

        private String executeWrapped(String subcommand, ConnectionOperation operation)
                throws IOException, GMException, GMServiceException {
            GMExecutionListener listener = pool.getExecutionListener();
            if (GMExecutionListener.NOOP.equals(listener)) {
                synchronized (lock) {
                    return operation.run(requireOpen());
                }
            }
            long execStart = System.nanoTime();
            Outcome outcome = Outcome.SUCCESS;
            try {
                synchronized (lock) {
                    return operation.run(requireOpen());
                }
            } catch (Throwable t) {
                outcome = ExecutionSupport.classify(t);
                throw t;
            } finally {
                ExecutionSupport.notify(
                        listener, subcommand, Duration.ZERO, Duration.ofNanos(System.nanoTime() - execStart), outcome);
            }
        }

        @Override
        public void close() {
            PooledGMConnection current;
            synchronized (lock) {
                current = real.getAndSet(null);
                if (current == null) {
                    return;
                }
                pool.releaseObject(current);
            }
            cleanable.clean();
        }

        private PooledGMConnection requireOpen() throws GMServiceException {
            PooledGMConnection current = real.get();
            if (current == null) {
                throw new GMServiceException("GMConnection is already closed.");
            }
            return current;
        }
    }
}
