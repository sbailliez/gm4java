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

import org.apache.commons.pool2.PooledObjectFactory;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.gm4java.engine.GMConnection;

import java.time.Duration;
import java.util.Objects;

/**
 * Configuration of {@link PooledGMService} backed by Apache Commons Pool 2 ({@link GenericObjectPoolConfig}).
 * <p>
 * Existing millisecond-based getters and setters are preserved for compatibility alongside {@link Duration}-based
 * alternatives.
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

    private final GenericObjectPoolConfig<PooledGMConnection> config = new GenericObjectPoolConfig<>();
    private WhenExhaustedAction whenExhaustedAction = WhenExhaustedAction.BLOCK;
    private String gmPath = DEFAULT_GM_PATH;
    private int evictAfterNumberOfUse = DEFAULT_EVICT_AFTER_NUMBER_OF_USE;
    private Duration commandTimeout = Duration.ZERO;

    /**
     * Creates a new configuration with default settings (JMX disabled by default).
     */
    public GMConnectionPoolConfig() {
        config.setJmxEnabled(false);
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
        return config.getMaxWaitDuration().toMillis();
    }

    /**
     * Sets the maximum amount of time (in milliseconds) the {@link PooledGMService#getConnection()} method should block
     * before throwing an exception when the pool is exhausted and the {@link #setWhenExhaustedAction "when exhausted"
     * action} is {@link WhenExhaustedAction#BLOCK}.
     *
     * When less than or equal to 0, the {@link PooledGMService#getConnection()} method may block indefinitely.
     *
     * @param maxWait
     *            maximum number of milliseconds to block when getting an {@link GMConnection}.
     * @see #getMaxWait
     * @see #setMaxWaitDuration
     */
    public void setMaxWait(long maxWait) {
        config.setMaxWait(Duration.ofMillis(maxWait));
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
        return config.getDurationBetweenEvictionRuns().toMillis();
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
        return config.getMinEvictableIdleDuration().toMillis();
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
        return config.getSoftMinEvictableIdleDuration().toMillis();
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

    @SuppressWarnings("deprecation")
    GenericObjectPoolConfig<PooledGMConnection> toPool2Config() {
        GenericObjectPoolConfig<PooledGMConnection> poolConfig = config.clone();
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
}
