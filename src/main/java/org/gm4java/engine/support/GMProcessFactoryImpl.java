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

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementation of {@link GMProcessFactory} that detects the installed GraphicsMagick version once (thread safely)
 * and assigns unique per-process {@code -pass}/{@code -fail} sentinel tokens to prevent batch protocol desync.
 * <p>
 * Currently, it removes the {@code -safe-mode} option when starting GraphicsMagick 1.3.22 and later versions.
 *
 * @author Roy Sindre Norangshol
 * @author Kenneth Xu
 */
class GMProcessFactoryImpl implements GMProcessFactory {
    /** Default builder creating {@link GMProcessFactoryImpl} instances. */
    public static final GMProcessFactory.Builder BUILDER = new GMProcessFactory.Builder() {
        @Override
        public GMProcessFactory buildFactory(String gmPath) {
            return new GMProcessFactoryImpl(ReaderWriterProcessImpl.FACTORY, gmPath, Map.of());
        }

        @Override
        public GMProcessFactory buildFactory(String gmPath, Map<String, String> environment) {
            return new GMProcessFactoryImpl(ReaderWriterProcessImpl.FACTORY, gmPath, environment);
        }
    };

    private static final String PASS_PREFIX = "__GM4JAVA_OK_";
    private static final String FAIL_PREFIX = "__GM4JAVA_NG_";
    private static final String SENTINEL_SUFFIX = "__";

    private static final Pattern VERSION_LINE_PATTERN = Pattern.compile("^GraphicsMagick\\s+(\\S+)");
    private static final GMVersion VERSION_1_3_22 = new GMVersion(1, 3, 22);

    private record DetectedFeatures(GMVersion version, boolean safeMode) {
    }

    private final ReaderWriterProcess.Factory factory;
    private final String gmPath;
    private final Map<String, String> environment;
    private volatile @Nullable DetectedFeatures features;

    GMProcessFactoryImpl(ReaderWriterProcess.Factory factory, String gmPath) {
        this(factory, gmPath, Map.of());
    }

    GMProcessFactoryImpl(ReaderWriterProcess.Factory factory, String gmPath, Map<String, String> environment) {
        this.factory = Objects.requireNonNull(factory, "factory");
        this.gmPath = Objects.requireNonNull(gmPath, "gmPath");
        this.environment = Map.copyOf(Objects.requireNonNull(environment, "environment"));
    }

    @Override
    public GMVersion getVersion() {
        try {
            return ensureFeatures().version();
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    @Override
    public String getGMPath() {
        return gmPath;
    }

    @Override
    public ReaderWriterProcess getProcess() throws IOException {
        DetectedFeatures detected = ensureFeatures();
        String token = UUID.randomUUID().toString().replace("-", "");
        String passSentinel = PASS_PREFIX + token + SENTINEL_SUFFIX;
        String failSentinel = FAIL_PREFIX + token + SENTINEL_SUFFIX;
        String[] gmCommand = buildGMCommand(gmPath, detected.safeMode(), passSentinel, failSentinel);
        return factory.getProcess(environment, passSentinel, failSentinel, gmCommand);
    }

    static String[] buildGMCommand(String gmPath, boolean safeMode, String passSentinel, String failSentinel) {
        if (safeMode) {
            return new String[] {
                    gmPath, "batch",
                    "-escape", "windows",
                    "-feedback", "on",
                    "-pass", passSentinel,
                    "-fail", failSentinel,
                    "-prompt", "off",
                    "-echo", "off",
                    "-safe-mode", "on",
                    "-"
            };
        }
        return new String[] {
                gmPath, "batch",
                "-escape", "windows",
                "-feedback", "on",
                "-pass", passSentinel,
                "-fail", failSentinel,
                "-prompt", "off",
                "-echo", "off",
                "-"
        };
    }

    static String[] getGMCommand(String gmPath) {
        return buildGMCommand(gmPath, false, Constants.GM_PASS, Constants.GM_FAIL);
    }

    static String[] getGMCommandSafeMode(String gmPath) {
        return buildGMCommand(gmPath, true, Constants.GM_PASS, Constants.GM_FAIL);
    }

    private DetectedFeatures ensureFeatures() throws IOException {
        DetectedFeatures current = features;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            current = features;
            if (current != null) {
                return current;
            }
            ReaderWriterProcess proc = factory.getProcess(
                    environment, Constants.GM_PASS, Constants.GM_FAIL, gmPath, "version");
            // Assuming version output begins with:
            // GraphicsMagick 1.3.49 2026-10-08 Q16 http://www.GraphicsMagick.org/
            try {
                String firstLine = proc.getReader().readLine();
                if (firstLine == null || firstLine.isBlank()) {
                    throw new IOException(String.format(
                            "Could not detect your GraphicsMagick version, is '%s' in PATH?", gmPath));
                }
                Matcher matcher = VERSION_LINE_PATTERN.matcher(firstLine.trim());
                if (!matcher.find()) {
                    throw new IOException(String.format(
                            "Unexpected output from '%s version': %s", gmPath, firstLine));
                }
                GMVersion version;
                try {
                    version = GMVersion.parse(matcher.group(1));
                } catch (IllegalArgumentException e) {
                    throw new IOException(String.format(
                            "Could not parse GraphicsMagick version from '%s version': %s", gmPath, firstLine), e);
                }
                boolean safeMode = version.compareTo(VERSION_1_3_22) < 0;
                current = new DetectedFeatures(version, safeMode);
                features = current;
                return current;
            } finally {
                proc.destroy();
            }
        }
    }
}
