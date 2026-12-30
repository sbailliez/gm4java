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
import dev.sokwelabs.gmagick4j.engine.GMExecutionListener;
import org.apache.commons.pool2.PooledObjectFactory;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;

import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Configuration of {@link PooledGMService} backed by Apache Commons Pool 2 ({@link GenericObjectPoolConfig}).
 * <p>
 * Existing millisecond-based getters and setters are preserved for compatibility alongside {@link Duration}-based
 * alternatives and a fluent {@link #builder()}.
 *
 * @author Kenneth Xu
 */
public class GMConnectionPoolConfig {

    /**
     * Default path to GraphicsMagick executable.
     */
    public static final String DEFAULT_GM_PATH = Constants.DEFAULT_GM_PATH;

    /**
     * Default value for the number of times a GraphicsMagick process can be used to execute commands before it gets
     * evicted from pool.
     */
    public static final int DEFAULT_EVICT_AFTER_NUMBER_OF_USE = 0;

    static final String ENV_OMP_NUM_THREADS = "OMP_NUM_THREADS";
    static final String ENV_MAGICK_TMPDIR = "MAGICK_TMPDIR";
    static final String ENV_MAGICK_LIMIT_MEMORY = "MAGICK_LIMIT_MEMORY";
    static final String ENV_MAGICK_LIMIT_MAP = "MAGICK_LIMIT_MAP";
    static final String ENV_MAGICK_LIMIT_DISK = "MAGICK_LIMIT_DISK";
    static final String ENV_MAGICK_LIMIT_PIXELS = "MAGICK_LIMIT_PIXELS";
    static final String ENV_MAGICK_LIMIT_WIDTH = "MAGICK_LIMIT_WIDTH";
    static final String ENV_MAGICK_LIMIT_HEIGHT = "MAGICK_LIMIT_HEIGHT";

    private static final Duration MIN_MILLIS_DURATION = Duration.ofMillis(Long.MIN_VALUE);
    private static final Duration MAX_MILLIS_DURATION = Duration.ofMillis(Long.MAX_VALUE);

    private final GenericObjectPoolConfig<PooledGMConnection> config = new GenericObjectPoolConfig<>();
    private final Map<String, String> environment = new LinkedHashMap<>();
    private WhenExhaustedAction whenExhaustedAction = WhenExhaustedAction.BLOCK;
    private String gmPath = DEFAULT_GM_PATH;
    private int evictAfterNumberOfUse = DEFAULT_EVICT_AFTER_NUMBER_OF_USE;
    private Duration commandTimeout = Duration.ZERO;
    private Duration maxConnectionLifetime = Duration.ZERO;
    private int maxOutputChars;
    private GMExecutionListener executionListener = GMExecutionListener.NOOP;

    /**
     * Creates a new configuration with default settings (JMX disabled by default).
     */
    public GMConnectionPoolConfig() {
        config.setJmxEnabled(false);
    }

    private GMConnectionPoolConfig(GMConnectionPoolConfig source) {
        this.config.setMaxTotal(source.config.getMaxTotal());
        this.config.setMaxIdle(source.config.getMaxIdle());
        this.config.setMinIdle(source.config.getMinIdle());
        this.config.setMaxWait(source.config.getMaxWaitDuration());
        this.config.setTestOnBorrow(source.config.getTestOnBorrow());
        this.config.setTestOnReturn(source.config.getTestOnReturn());
        this.config.setTestWhileIdle(source.config.getTestWhileIdle());
        this.config.setTimeBetweenEvictionRuns(source.config.getDurationBetweenEvictionRuns());
        this.config.setNumTestsPerEvictionRun(source.config.getNumTestsPerEvictionRun());
        this.config.setMinEvictableIdleDuration(source.config.getMinEvictableIdleDuration());
        this.config.setSoftMinEvictableIdleDuration(source.config.getSoftMinEvictableIdleDuration());
        this.config.setLifo(source.config.getLifo());
        this.config.setJmxEnabled(source.config.getJmxEnabled());
        this.whenExhaustedAction = source.whenExhaustedAction;
        this.gmPath = source.gmPath;
        this.evictAfterNumberOfUse = source.evictAfterNumberOfUse;
        this.commandTimeout = source.commandTimeout;
        this.maxConnectionLifetime = source.maxConnectionLifetime;
        this.maxOutputChars = source.maxOutputChars;
        this.executionListener = source.executionListener;
        this.environment.putAll(source.environment);
    }

    /**
     * Returns a new fluent builder for {@link GMConnectionPoolConfig}.
     *
     * @return a new {@link Builder}
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the maximum number of {@link GMConnection}s that can be allocated by the pool (checked out to clients, or
     * idle awaiting checkout) at a given time. When negative, there is no limit to the number of
     * {@link GMConnection}s that can be managed by the pool at one time.
     *
     * @return the cap on the total number of {@link GMConnection} instances managed by the pool.
     * @see #setMaxActive
     */
    public int getMaxActive() {
        return config.getMaxTotal();
    }

    /**
     * Sets the cap on the number of {@link GMConnection}s that can be allocated by the pool (checked out to clients, or
     * idle awaiting checkout) at a given time. Use a negative value for no limit.
     *
     * @param maxActive
     *            The cap on the total number of {@link GMConnection} instances managed by the pool. Negative values
     *            mean that there is no limit to the number of {@link GMConnection}s allocated by the pool.
     * @see #getMaxActive
     */
    public void setMaxActive(int maxActive) {
        config.setMaxTotal(maxActive);
    }

    /**
     * Returns the action to take when the {@link PooledGMService#getConnection()} method is invoked when the pool is
     * exhausted (the maximum number of "active" {@link GMConnection}s has been reached).
     *
     * @return one of {@link WhenExhaustedAction} enum value
     * @see #setWhenExhaustedAction
     */
    public WhenExhaustedAction getWhenExhaustedAction() {
        return whenExhaustedAction;
    }

    /**
     * Sets the action to take when the {@link PooledGMService#getConnection()} method is invoked when the pool is
     * exhausted (the maximum number of "active" {@link GMConnection}s has been reached).
     *
     * @param whenExhaustedAction
     *            the action to set
     * @see #getWhenExhaustedAction
     */
    public void setWhenExhaustedAction(WhenExhaustedAction whenExhaustedAction) {
        this.whenExhaustedAction = Objects.requireNonNull(whenExhaustedAction, "whenExhaustedAction");
    }

    /**
     * Returns the maximum amount of time (in milliseconds) the {@link PooledGMService#getConnection()} method should
     * block before throwing an exception when the pool is exhausted and the {@link #setWhenExhaustedAction
     * "when exhausted" action} is {@link WhenExhaustedAction#BLOCK}.
     *
     * When less than or equal to 0, the {@link PooledGMService#getConnection()} method may block indefinitely.
     *
     * @return maximum number of milliseconds to block when getting an {@link GMConnection}.
     * @see #setMaxWait
     * @see #getMaxWaitDuration
     */
    public long getMaxWait() {
        return safeToMillis(config.getMaxWaitDuration());
    }

    /**
     * Sets the maximum amount of time (in milliseconds) the {@link PooledGMService#getConnection()} method should block
     * before throwing an exception when the pool is exhausted and the {@link #setWhenExhaustedAction "when exhausted"
     * action} is {@link WhenExhaustedAction#BLOCK}.
     * <p>
     * When less than or equal to 0, the {@link PooledGMService#getConnection()} method blocks indefinitely (matching
     * Commons Pool 1 semantics).
     *
     * @param maxWait
     *            maximum number of milliseconds to block when getting an {@link GMConnection}.
     * @see #getMaxWait
     * @see #setMaxWaitDuration
     */
    public void setMaxWait(long maxWait) {
        config.setMaxWait(maxWait <= 0 ? Duration.ofMillis(-1) : Duration.ofMillis(maxWait));
    }

    /**
     * Returns the maximum duration to block when the pool is exhausted.
     *
     * @return maximum wait duration
     * @see #setMaxWaitDuration
     */
    public Duration getMaxWaitDuration() {
        return config.getMaxWaitDuration();
    }

    /**
     * Sets the maximum duration to block when the pool is exhausted.
     * <p>
     * Negative durations block indefinitely; {@link Duration#ZERO} fails immediately when no idle connection is
     * available.
     *
     * @param maxWaitDuration
     *            maximum wait duration
     * @see #getMaxWaitDuration
     */
    public void setMaxWaitDuration(Duration maxWaitDuration) {
        config.setMaxWait(Objects.requireNonNull(maxWaitDuration, "maxWaitDuration"));
    }

    /**
     * Returns the cap on the number of "idle" instances in the pool.
     *
     * @return the cap on the number of "idle" instances in the pool.
     * @see #setMaxIdle
     */
    public int getMaxIdle() {
        return config.getMaxIdle();
    }

    /**
     * Sets the cap on the number of "idle" instances in the pool. Use a negative value to indicate an unlimited number
     * of idle instances.
     *
     * @param maxIdle
     *            The cap on the number of "idle" instances in the pool.
     * @see #getMaxIdle
     */
    public void setMaxIdle(int maxIdle) {
        config.setMaxIdle(maxIdle);
    }

    /**
     * Sets the minimum number of {@link GMConnection}s allowed in the pool before the evictor thread (if active) spawns
     * new {@link GMConnection}s.
     *
     * @param minIdle
     *            The minimum number of {@link GMConnection}s.
     * @see #getMinIdle
     */
    public void setMinIdle(int minIdle) {
        config.setMinIdle(minIdle);
    }

    /**
     * Returns the minimum number of {@link GMConnection}s allowed in the pool before the evictor thread (if active)
     * spawns new {@link GMConnection}s.
     *
     * @return The minimum number of {@link GMConnection}s.
     * @see #setMinIdle
     */
    public int getMinIdle() {
        return config.getMinIdle();
    }

    /**
     * When {@code true}, {@link GMConnection}s will be validated before being returned by the
     * {@link PooledGMService#getConnection()} method.
     *
     * @return {@code true} if {@link GMConnection}s are validated before being returned.
     * @see #setTestOnGet
     */
    public boolean getTestOnGet() {
        return config.getTestOnBorrow();
    }

    /**
     * When {@code true}, {@link GMConnection}s will be validated before being returned by the
     * {@link PooledGMService#getConnection()} method.
     *
     * @param testOnGet
     *            {@code true} if {@link GMConnection}s should be validated before being returned.
     * @see #getTestOnGet
     */
    public void setTestOnGet(boolean testOnGet) {
        config.setTestOnBorrow(testOnGet);
    }

    /**
     * When {@code true}, {@link GMConnection}s will be {@link PooledObjectFactory#validateObject validated} before
     * being returned to the pool within {@link GenericObjectPool#returnObject}.
     *
     * @return {@code true} when {@link GMConnection}s will be validated after returned to the pool.
     * @see #setTestOnReturn
     */
    public boolean getTestOnReturn() {
        return config.getTestOnReturn();
    }

    /**
     * When {@code true}, {@link GMConnection}s will be {@link PooledObjectFactory#validateObject validated} before
     * being returned to the pool within {@link GenericObjectPool#returnObject}.
     *
     * @param testOnReturn
     *            {@code true} so {@link GMConnection}s will be validated after returned to the pool.
     * @see #getTestOnReturn
     */
    public void setTestOnReturn(boolean testOnReturn) {
        config.setTestOnReturn(testOnReturn);
    }

    /**
     * Returns the number of milliseconds to sleep between runs of the idle {@link GMConnection} evictor thread.
     *
     * @return number of milliseconds to sleep between evictor runs.
     * @see #setTimeBetweenEvictionRunsMillis
     */
    public long getTimeBetweenEvictionRunsMillis() {
        return safeToMillis(config.getDurationBetweenEvictionRuns());
    }

    /**
     * Sets the number of milliseconds to sleep between runs of the idle {@link GMConnection} evictor thread. When
     * non-positive, no idle {@link GMConnection} evictor thread will be run.
     *
     * @param timeBetweenEvictionRunsMillis
     *            number of milliseconds to sleep between evictor runs.
     * @see #getTimeBetweenEvictionRunsMillis
     */
    public void setTimeBetweenEvictionRunsMillis(long timeBetweenEvictionRunsMillis) {
        config.setTimeBetweenEvictionRuns(Duration.ofMillis(timeBetweenEvictionRunsMillis));
    }

    /**
     * Returns the duration between runs of the idle {@link GMConnection} evictor thread.
     *
     * @return duration between evictor runs
     * @see #setTimeBetweenEvictionRuns
     */
    public Duration getTimeBetweenEvictionRuns() {
        return config.getDurationBetweenEvictionRuns();
    }

    /**
     * Sets the duration between runs of the idle {@link GMConnection} evictor thread.
     *
     * @param timeBetweenEvictionRuns
     *            duration between evictor runs
     * @see #getTimeBetweenEvictionRuns
     */
    public void setTimeBetweenEvictionRuns(Duration timeBetweenEvictionRuns) {
        config.setTimeBetweenEvictionRuns(Objects.requireNonNull(timeBetweenEvictionRuns, "timeBetweenEvictionRuns"));
    }

    /**
     * Returns the max number of {@link GMConnection}s to examine during each run of the idle {@link GMConnection}
     * evictor thread (if any).
     *
     * @return max number of {@link GMConnection}s to examine during each evictor run.
     * @see #setNumTestsPerEvictionRun
     */
    public int getNumTestsPerEvictionRun() {
        return config.getNumTestsPerEvictionRun();
    }

    /**
     * Sets the max number of {@link GMConnection}s to examine during each run of the idle {@link GMConnection} evictor
     * thread (if any).
     *
     * @param numTestsPerEvictionRun
     *            max number of {@link GMConnection}s to examine during each evictor run.
     * @see #getNumTestsPerEvictionRun
     */
    public void setNumTestsPerEvictionRun(int numTestsPerEvictionRun) {
        config.setNumTestsPerEvictionRun(numTestsPerEvictionRun);
    }

    /**
     * Returns the minimum amount of time (in milliseconds) a {@link GMConnection} may sit idle in the pool before it is
     * eligible for eviction by the idle evictor (if any).
     *
     * @return minimum idle time in milliseconds
     * @see #setMinEvictableIdleTimeMillis
     */
    public long getMinEvictableIdleTimeMillis() {
        return safeToMillis(config.getMinEvictableIdleDuration());
    }

    /**
     * Sets the minimum amount of time (in milliseconds) a {@link GMConnection} may sit idle in the pool before it is
     * eligible for eviction by the idle evictor (if any).
     *
     * @param minEvictableIdleTimeMillis
     *            minimum idle time in milliseconds
     * @see #getMinEvictableIdleTimeMillis
     */
    public void setMinEvictableIdleTimeMillis(long minEvictableIdleTimeMillis) {
        config.setMinEvictableIdleDuration(Duration.ofMillis(minEvictableIdleTimeMillis));
    }

    /**
     * Returns the minimum duration a {@link GMConnection} may sit idle in the pool before it is eligible for eviction.
     *
     * @return minimum evictable idle duration
     * @see #setMinEvictableIdleDuration
     */
    public Duration getMinEvictableIdleDuration() {
        return config.getMinEvictableIdleDuration();
    }

    /**
     * Sets the minimum duration a {@link GMConnection} may sit idle in the pool before it is eligible for eviction.
     *
     * @param minEvictableIdleDuration
     *            minimum evictable idle duration
     * @see #getMinEvictableIdleDuration
     */
    public void setMinEvictableIdleDuration(Duration minEvictableIdleDuration) {
        config.setMinEvictableIdleDuration(
                Objects.requireNonNull(minEvictableIdleDuration, "minEvictableIdleDuration"));
    }

    /**
     * Returns the minimum amount of time (in milliseconds) a {@link GMConnection} may sit idle in the pool before it is
     * eligible for soft eviction (keeping at least {@code minIdle} connections in the pool).
     *
     * @return soft minimum idle time in milliseconds
     * @see #setSoftMinEvictableIdleTimeMillis
     */
    public long getSoftMinEvictableIdleTimeMillis() {
        return safeToMillis(config.getSoftMinEvictableIdleDuration());
    }

    /**
     * Sets the minimum amount of time (in milliseconds) a {@link GMConnection} may sit idle in the pool before it is
     * eligible for soft eviction (keeping at least {@code minIdle} connections in the pool).
     *
     * @param softMinEvictableIdleTimeMillis
     *            soft minimum idle time in milliseconds
     * @see #getSoftMinEvictableIdleTimeMillis
     */
    public void setSoftMinEvictableIdleTimeMillis(long softMinEvictableIdleTimeMillis) {
        config.setSoftMinEvictableIdleDuration(Duration.ofMillis(softMinEvictableIdleTimeMillis));
    }

    /**
     * Returns the soft minimum evictable idle duration.
     *
     * @return soft minimum evictable idle duration
     * @see #setSoftMinEvictableIdleDuration
     */
    public Duration getSoftMinEvictableIdleDuration() {
        return config.getSoftMinEvictableIdleDuration();
    }

    /**
     * Sets the soft minimum evictable idle duration.
     *
     * @param softMinEvictableIdleDuration
     *            soft minimum evictable idle duration
     * @see #getSoftMinEvictableIdleDuration
     */
    public void setSoftMinEvictableIdleDuration(Duration softMinEvictableIdleDuration) {
        config.setSoftMinEvictableIdleDuration(
                Objects.requireNonNull(softMinEvictableIdleDuration, "softMinEvictableIdleDuration"));
    }

    /**
     * When {@code true}, {@link GMConnection}s will be {@link PooledObjectFactory#validateObject validated} by the idle
     * evictor (if any).
     *
     * @return {@code true} when {@link GMConnection}s will be validated by the evictor.
     * @see #setTestWhileIdle
     */
    public boolean getTestWhileIdle() {
        return config.getTestWhileIdle();
    }

    /**
     * When {@code true}, {@link GMConnection}s will be {@link PooledObjectFactory#validateObject validated} by the idle
     * evictor (if any).
     *
     * @param testWhileIdle
     *            {@code true} so {@link GMConnection}s will be validated by the evictor.
     * @see #getTestWhileIdle
     */
    public void setTestWhileIdle(boolean testWhileIdle) {
        config.setTestWhileIdle(testWhileIdle);
    }

    /**
     * Whether or not the idle pool acts as a LIFO queue.
     *
     * @return {@code true} if the pool is configured to act as a LIFO queue
     */
    public boolean isLifo() {
        return config.getLifo();
    }

    /**
     * Sets the LIFO property of the pool.
     *
     * @param lifo
     *            the new value for the LIFO property
     */
    public void setLifo(boolean lifo) {
        config.setLifo(lifo);
    }

    /**
     * Returns whether JMX registration is enabled for the underlying Commons Pool 2 pool.
     *
     * @return {@code true} if JMX is enabled
     */
    public boolean isJmxEnabled() {
        return config.getJmxEnabled();
    }

    /**
     * Enables or disables JMX registration for the underlying Commons Pool 2 pool.
     *
     * @param jmxEnabled
     *            {@code true} to enable JMX registration
     */
    public void setJmxEnabled(boolean jmxEnabled) {
        config.setJmxEnabled(jmxEnabled);
    }

    /**
     * Gets the path to GraphicsMagick executable.
     *
     * @return the path to GraphicsMagick executable.
     */
    public String getGMPath() {
        return gmPath;
    }

    /**
     * Sets the path to GraphicsMagick executable.
     *
     * @param gmPath
     *            The path for the gm executable.
     */
    public void setGMPath(final String gmPath) {
        this.gmPath = Objects.requireNonNull(gmPath, "gmPath");
    }

    /**
     * Sets the path to GraphicsMagick executable.
     *
     * @param gmPath
     *            the path for the {@code gm} executable
     */
    public void setGMPath(final Path gmPath) {
        setGMPath(Objects.requireNonNull(gmPath, "gmPath").toString());
    }

    /**
     * Gets the number of times a GraphicsMagick process can be used to execute commands before it gets evicted and
     * destroyed. A non-positive value disables this feature.
     *
     * @return the max command count before eviction, or a non-positive value if disabled
     */
    public int getEvictAfterNumberOfUse() {
        return evictAfterNumberOfUse;
    }

    /**
     * Sets the number of times a GraphicsMagick process can be used to execute commands before it gets evicted and
     * destroyed. A non-positive value disables this feature.
     * <p>
     * <i>Note:</i> This setting doesn't guarantee the max number of times a GraphicsMagick process is used to execute
     * commands. Eviction occurs when the {@link GMConnection} is borrowed from or returned to the pool.
     *
     * @param evictAfterNumberOfUse
     *            the number of times a GraphicsMagick process can be used before eviction
     */
    public void setEvictAfterNumberOfUse(final int evictAfterNumberOfUse) {
        this.evictAfterNumberOfUse = evictAfterNumberOfUse;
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
     * Gets the maximum lifetime of a GraphicsMagick process before it is evicted from the pool.
     * A zero or negative duration disables lifetime-based eviction.
     *
     * @return maximum connection lifetime
     */
    public Duration getMaxConnectionLifetime() {
        return maxConnectionLifetime;
    }

    /**
     * Sets the maximum lifetime of a GraphicsMagick process before it is evicted from the pool.
     * A zero or negative duration disables lifetime-based eviction.
     *
     * @param maxConnectionLifetime
     *            maximum connection lifetime
     */
    public void setMaxConnectionLifetime(Duration maxConnectionLifetime) {
        this.maxConnectionLifetime = Objects.requireNonNull(maxConnectionLifetime, "maxConnectionLifetime");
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
     * Returns an immutable copy of the extra environment variables passed to GraphicsMagick processes.
     *
     * @return extra environment variables
     */
    public Map<String, String> getEnvironment() {
        return Map.copyOf(environment);
    }

    /**
     * Replaces the extra environment variables passed to GraphicsMagick processes.
     *
     * @param environment
     *            environment variables to set
     */
    public void setEnvironment(Map<String, String> environment) {
        Objects.requireNonNull(environment, "environment");
        this.environment.clear();
        environment.forEach(this::putEnvironment);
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
        this.environment.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(value, "value"));
    }

    /**
     * Sets {@code OMP_NUM_THREADS} for spawned GraphicsMagick processes.
     *
     * @param threads
     *            number of OpenMP threads (must be positive)
     */
    public void setOpenMpThreads(int threads) {
        if (threads <= 0) {
            throw new IllegalArgumentException("threads must be positive");
        }
        putEnvironment(ENV_OMP_NUM_THREADS, Integer.toString(threads));
    }

    /**
     * Sets {@code MAGICK_TMPDIR} for spawned GraphicsMagick processes.
     *
     * @param tempDirectory
     *            directory for GraphicsMagick temporary files
     */
    public void setTempDirectory(Path tempDirectory) {
        putEnvironment(ENV_MAGICK_TMPDIR, Objects.requireNonNull(tempDirectory, "tempDirectory").toString());
    }

    /**
     * Sets {@code MAGICK_LIMIT_MEMORY} for spawned GraphicsMagick processes (for example {@code "256MiB"}).
     *
     * @param limit
     *            memory limit specification
     */
    public void setMemoryLimit(String limit) {
        putEnvironment(ENV_MAGICK_LIMIT_MEMORY, limit);
    }

    /**
     * Sets {@code MAGICK_LIMIT_MAP} for spawned GraphicsMagick processes (for example {@code "512MiB"}).
     *
     * @param limit
     *            memory-map limit specification
     */
    public void setMapLimit(String limit) {
        putEnvironment(ENV_MAGICK_LIMIT_MAP, limit);
    }

    /**
     * Sets {@code MAGICK_LIMIT_DISK} for spawned GraphicsMagick processes (for example {@code "1GiB"}).
     *
     * @param limit
     *            disk limit specification
     */
    public void setDiskLimit(String limit) {
        putEnvironment(ENV_MAGICK_LIMIT_DISK, limit);
    }

    /**
     * Sets {@code MAGICK_LIMIT_PIXELS} for spawned GraphicsMagick processes (for example {@code "100MP"}).
     *
     * @param limit
     *            pixel count limit specification
     */
    public void setPixelsLimit(String limit) {
        putEnvironment(ENV_MAGICK_LIMIT_PIXELS, limit);
    }

    /**
     * Sets {@code MAGICK_LIMIT_WIDTH} for spawned GraphicsMagick processes (for example {@code "10KP"}).
     *
     * @param limit
     *            image width limit specification
     */
    public void setWidthLimit(String limit) {
        putEnvironment(ENV_MAGICK_LIMIT_WIDTH, limit);
    }

    /**
     * Sets {@code MAGICK_LIMIT_HEIGHT} for spawned GraphicsMagick processes (for example {@code "10KP"}).
     *
     * @param limit
     *            image height limit specification
     */
    public void setHeightLimit(String limit) {
        putEnvironment(ENV_MAGICK_LIMIT_HEIGHT, limit);
    }

    static long safeToMillis(Duration duration) {
        return clampToMillisRange(duration).toMillis();
    }

    static Duration clampToMillisRange(Duration duration) {
        if (duration.compareTo(MAX_MILLIS_DURATION) > 0) {
            return MAX_MILLIS_DURATION;
        }
        if (duration.compareTo(MIN_MILLIS_DURATION) < 0) {
            return MIN_MILLIS_DURATION;
        }
        return duration;
    }

    @SuppressWarnings("deprecation")
    GenericObjectPoolConfig<PooledGMConnection> toPool2Config() {
        GenericObjectPoolConfig<PooledGMConnection> poolConfig = config.clone();
        poolConfig.setMaxWait(clampToMillisRange(config.getMaxWaitDuration()));
        poolConfig.setTimeBetweenEvictionRuns(clampToMillisRange(config.getDurationBetweenEvictionRuns()));
        poolConfig.setMinEvictableIdleDuration(clampToMillisRange(config.getMinEvictableIdleDuration()));
        poolConfig.setSoftMinEvictableIdleDuration(clampToMillisRange(config.getSoftMinEvictableIdleDuration()));
        switch (whenExhaustedAction) {
            case BLOCK -> poolConfig.setBlockWhenExhausted(true);
            case FAIL -> poolConfig.setBlockWhenExhausted(false);
            case GROW -> {
                poolConfig.setBlockWhenExhausted(false);
                poolConfig.setMaxTotal(-1);
            }
            default -> throw new IllegalStateException("Unexpected whenExhaustedAction: " + whenExhaustedAction);
        }
        return poolConfig;
    }

    /**
     * Fluent builder for {@link GMConnectionPoolConfig}.
     */
    public static final class Builder {
        private final GMConnectionPoolConfig target = new GMConnectionPoolConfig();

        private Builder() {
        }

        public Builder maxActive(int maxActive) {
            target.setMaxActive(maxActive);
            return this;
        }

        public Builder maxIdle(int maxIdle) {
            target.setMaxIdle(maxIdle);
            return this;
        }

        public Builder minIdle(int minIdle) {
            target.setMinIdle(minIdle);
            return this;
        }

        public Builder whenExhaustedAction(WhenExhaustedAction action) {
            target.setWhenExhaustedAction(action);
            return this;
        }

        public Builder maxWait(Duration maxWaitDuration) {
            target.setMaxWaitDuration(maxWaitDuration);
            return this;
        }

        public Builder testOnGet(boolean testOnGet) {
            target.setTestOnGet(testOnGet);
            return this;
        }

        public Builder testOnReturn(boolean testOnReturn) {
            target.setTestOnReturn(testOnReturn);
            return this;
        }

        public Builder testWhileIdle(boolean testWhileIdle) {
            target.setTestWhileIdle(testWhileIdle);
            return this;
        }

        public Builder timeBetweenEvictionRuns(Duration duration) {
            target.setTimeBetweenEvictionRuns(duration);
            return this;
        }

        public Builder numTestsPerEvictionRun(int numTests) {
            target.setNumTestsPerEvictionRun(numTests);
            return this;
        }

        public Builder minEvictableIdleDuration(Duration duration) {
            target.setMinEvictableIdleDuration(duration);
            return this;
        }

        public Builder softMinEvictableIdleDuration(Duration duration) {
            target.setSoftMinEvictableIdleDuration(duration);
            return this;
        }

        public Builder lifo(boolean lifo) {
            target.setLifo(lifo);
            return this;
        }

        public Builder jmxEnabled(boolean jmxEnabled) {
            target.setJmxEnabled(jmxEnabled);
            return this;
        }

        public Builder gmPath(String gmPath) {
            target.setGMPath(gmPath);
            return this;
        }

        public Builder gmPath(Path gmPath) {
            target.setGMPath(gmPath);
            return this;
        }

        public Builder evictAfterNumberOfUse(int count) {
            target.setEvictAfterNumberOfUse(count);
            return this;
        }

        public Builder commandTimeout(Duration timeout) {
            target.setCommandTimeout(timeout);
            return this;
        }

        public Builder maxConnectionLifetime(Duration lifetime) {
            target.setMaxConnectionLifetime(lifetime);
            return this;
        }

        public Builder maxOutputChars(int maxOutputChars) {
            target.setMaxOutputChars(maxOutputChars);
            return this;
        }

        public Builder executionListener(GMExecutionListener executionListener) {
            target.setExecutionListener(executionListener);
            return this;
        }

        public Builder environment(String name, String value) {
            target.putEnvironment(name, value);
            return this;
        }

        /**
         * Merges the given environment variables into the builder without clearing previously set limits.
         *
         * @param environment
         *            environment variables to merge
         * @return this builder
         */
        public Builder environment(Map<String, String> environment) {
            Objects.requireNonNull(environment, "environment");
            environment.forEach(target::putEnvironment);
            return this;
        }

        public Builder openMpThreads(int threads) {
            target.setOpenMpThreads(threads);
            return this;
        }

        public Builder tempDirectory(Path tempDirectory) {
            target.setTempDirectory(tempDirectory);
            return this;
        }

        public Builder memoryLimit(String limit) {
            target.setMemoryLimit(limit);
            return this;
        }

        public Builder mapLimit(String limit) {
            target.setMapLimit(limit);
            return this;
        }

        public Builder diskLimit(String limit) {
            target.setDiskLimit(limit);
            return this;
        }

        public Builder pixelsLimit(String limit) {
            target.setPixelsLimit(limit);
            return this;
        }

        public Builder widthLimit(String limit) {
            target.setWidthLimit(limit);
            return this;
        }

        public Builder heightLimit(String limit) {
            target.setHeightLimit(limit);
            return this;
        }

        /**
         * Builds a copy of the configured {@link GMConnectionPoolConfig}.
         *
         * @return the built configuration
         */
        public GMConnectionPoolConfig build() {
            return new GMConnectionPoolConfig(target);
        }
    }
}
