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
package io.github.sokwelabs.gmagick4j.client;

import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable configuration for {@link GMClient}.
 */
public final class GMClientConfig {

    /**
     * Default executable name for GraphicsMagick.
     */
    public static final String DEFAULT_GM_PATH = "gm";

    private static final int DEFAULT_FAST_LANE_WORKERS = 2;
    private static final int MIN_SLOW_LANE_WORKERS = 2;
    private static final int MAX_SLOW_LANE_WORKERS = 8;
    private static final Duration DEFAULT_BORROW_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration DEFAULT_FAST_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration DEFAULT_SLOW_TIMEOUT = Duration.ofSeconds(30);
    private static final int DEFAULT_MAX_OUTPUT_CHARS = 1_048_576;
    private static final long DEFAULT_MAX_STREAMING_OUTPUT_BYTES = 64L * 1024L * 1024L;

    private final String gmPath;
    private final int fastLaneWorkers;
    private final int slowLaneWorkers;
    private final Duration borrowTimeout;
    private final Duration fastLaneTimeout;
    private final Duration slowLaneTimeout;
    private final int maxWorkerUses;
    private final Duration maxWorkerLifetime;
    private final long maxWorkerRssBytes;
    private final int maxOutputChars;
    private final long maxStreamingOutputBytes;
    private final boolean sniffInputs;
    private final boolean asyncReplacement;
    private final ClientExecutionListener executionListener;
    private final Map<String, String> environment;

    private GMClientConfig(Builder builder) {
        this.gmPath = builder.gmPath;
        this.fastLaneWorkers = builder.fastLaneWorkers;
        this.slowLaneWorkers = builder.slowLaneWorkers;
        this.borrowTimeout = builder.borrowTimeout;
        this.fastLaneTimeout = builder.fastLaneTimeout;
        this.slowLaneTimeout = builder.slowLaneTimeout;
        this.maxWorkerUses = builder.maxWorkerUses;
        this.maxWorkerLifetime = builder.maxWorkerLifetime;
        this.maxWorkerRssBytes = builder.maxWorkerRssBytes;
        this.maxOutputChars = builder.maxOutputChars;
        this.maxStreamingOutputBytes = builder.maxStreamingOutputBytes;
        this.sniffInputs = builder.sniffInputs;
        this.asyncReplacement = builder.asyncReplacement;
        this.executionListener = builder.executionListener;
        this.environment = Map.copyOf(builder.environment);
    }

    /**
     * Returns a new fluent builder pre-configured with production-safe defaults.
     *
     * @return a new {@link Builder}
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a default {@link GMClientConfig}.
     *
     * @return default configuration
     */
    public static GMClientConfig defaults() {
        return builder().build();
    }

    public String gmPath() {
        return gmPath;
    }

    public int fastLaneWorkers() {
        return fastLaneWorkers;
    }

    public int slowLaneWorkers() {
        return slowLaneWorkers;
    }

    public Duration borrowTimeout() {
        return borrowTimeout;
    }

    public Duration fastLaneTimeout() {
        return fastLaneTimeout;
    }

    public Duration slowLaneTimeout() {
        return slowLaneTimeout;
    }

    public int maxWorkerUses() {
        return maxWorkerUses;
    }

    public Duration maxWorkerLifetime() {
        return maxWorkerLifetime;
    }

    public long maxWorkerRssBytes() {
        return maxWorkerRssBytes;
    }

    public int maxOutputChars() {
        return maxOutputChars;
    }

    public long maxStreamingOutputBytes() {
        return maxStreamingOutputBytes;
    }

    public boolean sniffInputs() {
        return sniffInputs;
    }

    public boolean asyncReplacement() {
        return asyncReplacement;
    }

    public ClientExecutionListener executionListener() {
        return executionListener;
    }

    public Map<String, String> environment() {
        return environment;
    }

    /**
     * Fluent builder for {@link GMClientConfig}.
     */
    public static final class Builder {
        private String gmPath = DEFAULT_GM_PATH;
        private int fastLaneWorkers = DEFAULT_FAST_LANE_WORKERS;
        private int slowLaneWorkers = Math.max(
                MIN_SLOW_LANE_WORKERS, Math.min(MAX_SLOW_LANE_WORKERS, Runtime.getRuntime().availableProcessors()));
        private Duration borrowTimeout = DEFAULT_BORROW_TIMEOUT;
        private Duration fastLaneTimeout = DEFAULT_FAST_TIMEOUT;
        private Duration slowLaneTimeout = DEFAULT_SLOW_TIMEOUT;
        private int maxWorkerUses;
        private Duration maxWorkerLifetime = Duration.ZERO;
        private long maxWorkerRssBytes;
        private int maxOutputChars = DEFAULT_MAX_OUTPUT_CHARS;
        private long maxStreamingOutputBytes = DEFAULT_MAX_STREAMING_OUTPUT_BYTES;
        private boolean sniffInputs = true;
        private boolean asyncReplacement = true;
        private ClientExecutionListener executionListener = ClientExecutionListener.NOOP;
        private final Map<String, String> environment = new LinkedHashMap<>();

        private Builder() {
            environment.put("OMP_NUM_THREADS", "1");
        }

        public Builder gmPath(String gmPath) {
            this.gmPath = Objects.requireNonNull(gmPath, "gmPath");
            return this;
        }

        public Builder gmPath(Path gmPath) {
            this.gmPath = Objects.requireNonNull(gmPath, "gmPath").toString();
            return this;
        }

        public Builder fastLaneWorkers(int fastLaneWorkers) {
            if (fastLaneWorkers < 1) {
                throw new IllegalArgumentException("fastLaneWorkers must be at least 1");
            }
            this.fastLaneWorkers = fastLaneWorkers;
            return this;
        }

        public Builder slowLaneWorkers(int slowLaneWorkers) {
            if (slowLaneWorkers < 1) {
                throw new IllegalArgumentException("slowLaneWorkers must be at least 1");
            }
            this.slowLaneWorkers = slowLaneWorkers;
            return this;
        }

        public Builder borrowTimeout(Duration borrowTimeout) {
            this.borrowTimeout = Objects.requireNonNull(borrowTimeout, "borrowTimeout");
            return this;
        }

        public Builder fastLaneTimeout(Duration fastLaneTimeout) {
            this.fastLaneTimeout = Objects.requireNonNull(fastLaneTimeout, "fastLaneTimeout");
            return this;
        }

        public Builder slowLaneTimeout(Duration slowLaneTimeout) {
            this.slowLaneTimeout = Objects.requireNonNull(slowLaneTimeout, "slowLaneTimeout");
            return this;
        }

        public Builder maxWorkerUses(int maxWorkerUses) {
            if (maxWorkerUses < 0) {
                throw new IllegalArgumentException("maxWorkerUses must not be negative");
            }
            this.maxWorkerUses = maxWorkerUses;
            return this;
        }

        public Builder maxWorkerLifetime(Duration maxWorkerLifetime) {
            this.maxWorkerLifetime = Objects.requireNonNull(maxWorkerLifetime, "maxWorkerLifetime");
            return this;
        }

        public Builder maxWorkerRssBytes(long maxWorkerRssBytes) {
            if (maxWorkerRssBytes < 0L) {
                throw new IllegalArgumentException("maxWorkerRssBytes must not be negative");
            }
            this.maxWorkerRssBytes = maxWorkerRssBytes;
            return this;
        }

        public Builder maxOutputChars(int maxOutputChars) {
            if (maxOutputChars < 0) {
                throw new IllegalArgumentException("maxOutputChars must not be negative");
            }
            this.maxOutputChars = maxOutputChars;
            return this;
        }

        public Builder maxStreamingOutputBytes(long maxStreamingOutputBytes) {
            if (maxStreamingOutputBytes <= 0L) {
                throw new IllegalArgumentException("maxStreamingOutputBytes must be positive");
            }
            this.maxStreamingOutputBytes = maxStreamingOutputBytes;
            return this;
        }

        public Builder sniffInputs(boolean sniffInputs) {
            this.sniffInputs = sniffInputs;
            return this;
        }

        public Builder asyncReplacement(boolean asyncReplacement) {
            this.asyncReplacement = asyncReplacement;
            return this;
        }

        public Builder executionListener(ClientExecutionListener executionListener) {
            this.executionListener = Objects.requireNonNull(executionListener, "executionListener");
            return this;
        }

        public Builder openMpThreads(int threads) {
            if (threads <= 0) {
                throw new IllegalArgumentException("threads must be positive");
            }
            return environment("OMP_NUM_THREADS", Integer.toString(threads));
        }

        public Builder tempDirectory(Path tempDirectory) {
            return environment("MAGICK_TMPDIR", Objects.requireNonNull(tempDirectory, "tempDirectory").toString());
        }

        public Builder memoryLimit(String limit) {
            return environment("MAGICK_LIMIT_MEMORY", limit);
        }

        public Builder mapLimit(String limit) {
            return environment("MAGICK_LIMIT_MAP", limit);
        }

        public Builder diskLimit(String limit) {
            return environment("MAGICK_LIMIT_DISK", limit);
        }

        public Builder pixelsLimit(String limit) {
            return environment("MAGICK_LIMIT_PIXELS", limit);
        }

        public Builder widthLimit(String limit) {
            return environment("MAGICK_LIMIT_WIDTH", limit);
        }

        public Builder heightLimit(String limit) {
            return environment("MAGICK_LIMIT_HEIGHT", limit);
        }

        public Builder environment(String name, String value) {
            environment.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(value, "value"));
            return this;
        }

        public Builder environment(Map<String, String> entries) {
            Objects.requireNonNull(entries, "entries");
            entries.forEach(this::environment);
            return this;
        }

        public GMClientConfig build() {
            return new GMClientConfig(this);
        }
    }
}
