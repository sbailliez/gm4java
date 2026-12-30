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
package io.github.sokwelabs.gmagick4j.engine;

import org.jspecify.annotations.Nullable;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Zero-process filesystem locator for the GraphicsMagick ({@code gm}) executable.
 */
final class GMExecutableFinder {
    private static final int MIN_QUOTED_LENGTH = 2;
    private static final List<String> WINDOWS_EXECUTABLES = List.of("gm.exe", "gm");
    private static final List<String> UNIX_EXECUTABLES = List.of("gm");
    private static final List<Path> UNIX_FALLBACK_PATHS = List.of(
            Path.of("/opt/homebrew/bin/gm"),
            Path.of("/usr/local/bin/gm"),
            Path.of("/usr/bin/gm"),
            Path.of("/opt/local/bin/gm"));

    private GMExecutableFinder() {
    }

    static Optional<Path> findExecutable(List<String> extraCandidates) {
        return findExecutable(
                extraCandidates,
                System.getenv("PATH"),
                File.pathSeparator,
                isWindows(),
                UNIX_FALLBACK_PATHS);
    }

    static Optional<Path> findExecutable(
            List<String> extraCandidates,
            @Nullable String pathEnv,
            String pathSeparator,
            boolean isWindows,
            List<Path> unixFallbacks) {
        Objects.requireNonNull(extraCandidates, "extraCandidates");
        for (String candidate : extraCandidates) {
            Objects.requireNonNull(candidate, "extraCandidates element");
        }

        for (String candidate : extraCandidates) {
            Optional<Path> resolved = resolveExtraCandidate(candidate, pathEnv, pathSeparator, isWindows);
            if (resolved.isPresent()) {
                return resolved;
            }
        }

        List<String> defaultNames = defaultNames(isWindows);
        Optional<Path> fromPath = findInPath(defaultNames, pathEnv, pathSeparator, isWindows);
        if (fromPath.isPresent()) {
            return fromPath;
        }

        if (!isWindows) {
            for (Path fallback : unixFallbacks) {
                if (isExecutableFile(fallback)) {
                    return Optional.of(fallback);
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<Path> resolveExtraCandidate(
            String candidate,
            @Nullable String pathEnv,
            String pathSeparator,
            boolean isWindows) {
        if (candidate.isBlank()) {
            return Optional.empty();
        }
        if (isBareName(candidate, isWindows)) {
            return findInPath(candidateNames(candidate, isWindows), pathEnv, pathSeparator, isWindows);
        }
        Path path;
        try {
            path = Path.of(candidate);
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
        if (Files.isDirectory(path)) {
            return findInDirectory(path, defaultNames(isWindows));
        }
        if (isExecutableFile(path)) {
            return Optional.of(path.toAbsolutePath().normalize());
        }
        return Optional.empty();
    }

    private static Optional<Path> findInPath(
            List<String> names,
            @Nullable String pathEnv,
            String pathSeparator,
            boolean isWindows) {
        if (pathEnv == null || pathEnv.isBlank()) {
            return Optional.empty();
        }
        int start = 0;
        int sepLen = pathSeparator.length();
        while (start <= pathEnv.length()) {
            int next = sepLen == 0 ? -1 : pathEnv.indexOf(pathSeparator, start);
            String rawEntry = next < 0 ? pathEnv.substring(start) : pathEnv.substring(start, next);
            start = next < 0 ? pathEnv.length() + 1 : next + sepLen;
            if (rawEntry.isBlank()) {
                continue;
            }
            String entry = stripOuterQuotes(rawEntry, isWindows);
            if (entry.isBlank()) {
                continue;
            }
            Path directory;
            try {
                directory = Path.of(entry);
            } catch (InvalidPathException e) {
                continue;
            }
            Optional<Path> found = findInDirectory(directory, names);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static Optional<Path> findInDirectory(Path directory, List<String> names) {
        for (String name : names) {
            Path candidate;
            try {
                candidate = directory.resolve(name);
            } catch (InvalidPathException e) {
                continue;
            }
            if (isExecutableFile(candidate)) {
                return Optional.of(candidate.toAbsolutePath().normalize());
            }
        }
        return Optional.empty();
    }

    private static String stripOuterQuotes(String entry, boolean isWindows) {
        if (isWindows && entry.length() >= MIN_QUOTED_LENGTH && entry.startsWith("\"") && entry.endsWith("\"")) {
            return entry.substring(1, entry.length() - 1);
        }
        return entry;
    }

    private static boolean isBareName(String candidate, boolean isWindows) {
        return candidate.indexOf('/') < 0 && (!isWindows || candidate.indexOf('\\') < 0);
    }

    private static List<String> defaultNames(boolean isWindows) {
        return isWindows ? WINDOWS_EXECUTABLES : UNIX_EXECUTABLES;
    }

    private static List<String> candidateNames(String candidate, boolean isWindows) {
        if (isWindows && !candidate.toLowerCase(Locale.ROOT).endsWith(".exe")) {
            return List.of(candidate + ".exe", candidate);
        }
        return List.of(candidate);
    }

    private static boolean isExecutableFile(Path path) {
        return Files.isRegularFile(path) && Files.isExecutable(path);
    }

    private static boolean isWindows() {
        String os = System.getProperty("os.name", "");
        return os.toLowerCase(Locale.ROOT).contains("win");
    }
}
