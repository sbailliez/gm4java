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
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementation of {@link GMProcessFactory} that detects the installed GraphicsMagick version once (thread safely).
 * <p>
 * Currently, it removes the {@code -safe-mode} option when starting GraphicsMagick 1.3.22 and later versions.
 *
 * @author Roy Sindre Norangshol
 * @author Kenneth Xu
 */
class GMProcessFactoryImpl implements GMProcessFactory {
    /** Default builder creating {@link GMProcessFactoryImpl} instances. */
    public static final GMProcessFactory.Builder BUILDER =
            gmPath -> new GMProcessFactoryImpl(ReaderWriterProcessImpl.FACTORY, gmPath);

    private static final List<String> GM_COMMAND_SAFE_MODE = List.of(
            Constants.DEFAULT_GM_PATH, "batch",
            "-escape", "windows",
            "-feedback", "on",
            "-pass", Constants.GM_PASS,
            "-fail", Constants.GM_FAIL,
            "-prompt", "off",
            "-echo", "off",
            "-safe-mode", "on",
            "-"
    );
    private static final List<String> GM_COMMAND = List.of(
            Constants.DEFAULT_GM_PATH, "batch",
            "-escape", "windows",
            "-feedback", "on",
            "-pass", Constants.GM_PASS,
            "-fail", Constants.GM_FAIL,
            "-prompt", "off",
            "-echo", "off",
            "-"
    );

    private static final Pattern VERSION_LINE_PATTERN = Pattern.compile("^GraphicsMagick\\s+(\\S+)");
    private static final GMVersion VERSION_1_3_22 = new GMVersion(1, 3, 22);

    private record DetectedFeatures(GMVersion version, String[] gmCommand) {
    }

    private final ReaderWriterProcess.Factory factory;
    private final String gmPath;
    private volatile @Nullable DetectedFeatures features;

    GMProcessFactoryImpl(ReaderWriterProcess.Factory factory, String gmPath) {
        this.factory = Objects.requireNonNull(factory, "factory");
        this.gmPath = Objects.requireNonNull(gmPath, "gmPath");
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
        return factory.getProcess(ensureFeatures().gmCommand().clone());
    }

    static String[] getGMCommand(String gmPath) {
        String[] gmCommand = GM_COMMAND.toArray(String[]::new);
        gmCommand[0] = gmPath;
        return gmCommand;
    }

    static String[] getGMCommandSafeMode(String gmPath) {
        String[] gmCommand = GM_COMMAND_SAFE_MODE.toArray(String[]::new);
        gmCommand[0] = gmPath;
        return gmCommand;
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
            ReaderWriterProcess proc = factory.getProcess(gmPath, "version");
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
                String[] gmCommand = version.compareTo(VERSION_1_3_22) >= 0
                        ? getGMCommand(gmPath)
                        : getGMCommandSafeMode(gmPath);
                current = new DetectedFeatures(version, gmCommand);
                features = current;
                return current;
            } finally {
                proc.destroy();
            }
        }
    }
}
