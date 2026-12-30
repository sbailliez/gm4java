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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;

/**
 * Reads OS resident set size (RSS) for a worker process without external dependencies.
 * <p>
 * On Linux this reads {@code /proc/<pid>/status} directly (zero subprocesses). On macOS and other Unix platforms it
 * falls back to {@code ps -o rss= -p <pid>}. On Windows or error it returns {@link OptionalLong#empty()}.
 */
final class ProcessRssReader {

    private static final long BYTES_PER_KIB = 1024L;
    private static final long PS_TIMEOUT_MILLIS = 500L;
    private static final int MAX_PS_OUTPUT_BYTES = 128;
    private static final boolean IS_LINUX = System.getProperty("os.name", "")
            .toLowerCase(Locale.ROOT).contains("linux");
    private static final boolean IS_WINDOWS = System.getProperty("os.name", "")
            .toLowerCase(Locale.ROOT).contains("win");

    @FunctionalInterface
    interface RssProvider {
        OptionalLong readRssBytes(long pid);
    }

    static final RssProvider SYSTEM = ProcessRssReader::readSystemRssBytes;

    private ProcessRssReader() {
    }

    private static OptionalLong readSystemRssBytes(long pid) {
        if (pid <= 0L || IS_WINDOWS) {
            return OptionalLong.empty();
        }
        if (IS_LINUX) {
            Path statusPath = Path.of("/proc", Long.toString(pid), "status");
            try {
                if (Files.isReadable(statusPath)) {
                    return parseProcStatusVmRss(Files.readString(statusPath, StandardCharsets.US_ASCII));
                }
            } catch (IOException e) {
                return OptionalLong.empty();
            }
        }
        Process ps = null;
        try {
            ps = new ProcessBuilder("ps", "-o", "rss=", "-p", Long.toString(pid))
                    .redirectErrorStream(false)
                    .start();
            byte[] buf;
            try (InputStream in = ps.getInputStream()) {
                buf = in.readNBytes(MAX_PS_OUTPUT_BYTES);
            }
            if (!ps.waitFor(PS_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS) || ps.exitValue() != 0) {
                return OptionalLong.empty();
            }
            return parsePsRssKb(new String(buf, StandardCharsets.US_ASCII));
        } catch (IOException e) {
            return OptionalLong.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return OptionalLong.empty();
        } finally {
            if (ps != null) {
                ps.destroyForcibly();
            }
        }
    }

    static OptionalLong parseProcStatusVmRss(String content) {
        int start = 0;
        int len = content.length();
        while (start < len) {
            int end = content.indexOf('\n', start);
            String line = end < 0 ? content.substring(start) : content.substring(start, end);
            start = end < 0 ? len : end + 1;
            if (line.startsWith("VmRSS:")) {
                return parseFirstLongTimesKiB(line.substring("VmRSS:".length()));
            }
        }
        return OptionalLong.empty();
    }

    static OptionalLong parsePsRssKb(String output) {
        return parseFirstLongTimesKiB(output);
    }

    private static OptionalLong parseFirstLongTimesKiB(String text) {
        int i = 0;
        int len = text.length();
        while (i < len && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        int numStart = i;
        while (i < len && Character.isDigit(text.charAt(i))) {
            i++;
        }
        if (i == numStart) {
            return OptionalLong.empty();
        }
        try {
            long kib = Long.parseLong(text.substring(numStart, i));
            return kib >= 0L && kib <= Long.MAX_VALUE / BYTES_PER_KIB
                    ? OptionalLong.of(kib * BYTES_PER_KIB)
                    : OptionalLong.empty();
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }
}
