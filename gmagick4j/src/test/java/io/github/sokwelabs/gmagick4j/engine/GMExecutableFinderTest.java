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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

class GMExecutableFinderTest {

    @TempDir
    Path tempDir;

    @Test
    void extraCandidates_takePrecedenceOverPathAndFallbacks() throws Exception {
        Path extraGm = createExecutable(tempDir.resolve("custom/gm"));
        Path pathDir = Files.createDirectories(tempDir.resolve("bin"));
        createExecutable(pathDir.resolve("gm"));
        Path fallbackGm = createExecutable(tempDir.resolve("fallback/gm"));

        Optional<Path> found = GMExecutableFinder.findExecutable(
                List.of(extraGm.toString()),
                pathDir.toString(),
                ":",
                false,
                List.of(fallbackGm));

        assertThat(found).contains(extraGm.toAbsolutePath().normalize());
    }

    @Test
    void extraCandidates_acceptDirectoryContainingGm() throws Exception {
        Path customDir = Files.createDirectories(tempDir.resolve("custom-bin"));
        Path customGm = createExecutable(customDir.resolve("gm"));

        Optional<Path> found = GMExecutableFinder.findExecutable(
                List.of(customDir.toString()),
                null,
                ":",
                false,
                List.of());

        assertThat(found).contains(customGm.toAbsolutePath().normalize());
    }

    @Test
    void extraCandidates_acceptBareNameResolvedInPath() throws Exception {
        Path pathDir = Files.createDirectories(tempDir.resolve("bin"));
        Path aliasGm = createExecutable(pathDir.resolve("graphicsmagick"));
        createExecutable(pathDir.resolve("gm"));

        Optional<Path> found = GMExecutableFinder.findExecutable(
                List.of("graphicsmagick"),
                pathDir.toString(),
                ":",
                false,
                List.of());

        assertThat(found).contains(aliasGm.toAbsolutePath().normalize());
    }

    @Test
    void extraCandidates_skipBlankMissingNonExecutableAndInvalidEntries() throws Exception {
        Path nonExec = Files.writeString(tempDir.resolve("gm-nonexec"), "#!/bin/sh\n");
        assertThat(Files.isExecutable(nonExec)).isFalse();
        Path validGm = createExecutable(tempDir.resolve("valid/gm"));

        Optional<Path> found = GMExecutableFinder.findExecutable(
                List.of("", "   ", tempDir.resolve("missing/gm").toString(), nonExec.toString(),
                        "bad\0path", validGm.toString()),
                null,
                ":",
                false,
                List.of());

        assertThat(found).contains(validGm.toAbsolutePath().normalize());
    }

    @Test
    void pathSearch_respectsOrderSkipsEmptyAndInvalidEntriesAndFollowsSymlinks() throws Exception {
        Path firstDir = Files.createDirectories(tempDir.resolve("first"));
        Files.writeString(firstDir.resolve("gm"), "not executable");
        Path realDir = Files.createDirectories(tempDir.resolve("real"));
        Path realGm = createExecutable(realDir.resolve("real-gm"));
        Path symlinkDir = Files.createDirectories(tempDir.resolve("symlink-bin"));
        Path symlinkGm = Files.createSymbolicLink(symlinkDir.resolve("gm"), realGm);
        Path thirdDir = Files.createDirectories(tempDir.resolve("third"));
        createExecutable(thirdDir.resolve("gm"));

        String pathEnv = "::  :" + firstDir + ":bad\0dir:" + symlinkDir + ":" + thirdDir;
        Optional<Path> found = GMExecutableFinder.findExecutable(List.of(), pathEnv, ":", false, List.of());

        assertThat(found).contains(symlinkGm.toAbsolutePath().normalize());
    }

    @Test
    void unixFallbacks_usedWhenPathMissingOrDoesNotContainGm() throws Exception {
        Path emptyPathDir = Files.createDirectories(tempDir.resolve("empty"));
        Path missingFallback = tempDir.resolve("missing/gm");
        Path nonExecFallback = tempDir.resolve("nonexec/gm-dir");
        Files.createDirectories(nonExecFallback.getParent());
        Files.writeString(nonExecFallback, "x");
        Path validFallback = createExecutable(tempDir.resolve("homebrew/bin/gm"));
        Path secondFallback = createExecutable(tempDir.resolve("usr/local/bin/gm"));

        assertThat(GMExecutableFinder.findExecutable(
                List.of(), null, ":", false, List.of(missingFallback, nonExecFallback, validFallback, secondFallback)))
                .contains(validFallback);
        assertThat(GMExecutableFinder.findExecutable(
                List.of(), emptyPathDir.toString(), ":", false, List.of(validFallback)))
                .contains(validFallback);
        assertThat(GMExecutableFinder.findExecutable(
                List.of(), "   ", ":", false, List.of(validFallback)))
                .contains(validFallback);
    }

    @Test
    void windowsMode_prefersExeSupportsQuotedPathEntriesAndSkipsUnixFallbacks() throws Exception {
        Path winDir = Files.createDirectories(tempDir.resolve("Program Files/GM"));
        Path gmExe = createExecutable(winDir.resolve("gm.exe"));
        Path unixFallback = createExecutable(tempDir.resolve("unix/gm"));

        // Quoted PATH entry matches gm.exe
        assertThat(GMExecutableFinder.findExecutable(
                List.of(), "\" \";\"" + winDir + "\"", ";", true, List.of(unixFallback)))
                .contains(gmExe.toAbsolutePath().normalize());

        // Bare candidate without .exe appends .exe
        Path aliasExe = createExecutable(winDir.resolve("mygm.exe"));
        assertThat(GMExecutableFinder.findExecutable(
                List.of("mygm"), winDir.toString(), ";", true, List.of(unixFallback)))
                .contains(aliasExe.toAbsolutePath().normalize());

        // Bare candidate already ending with .exe does not append a duplicate .exe suffix
        Path exactExe = createExecutable(winDir.resolve("exact.exe"));
        assertThat(GMExecutableFinder.findExecutable(
                List.of("exact.exe"), winDir.toString(), ";", true, List.of()))
                .contains(exactExe.toAbsolutePath().normalize());

        // Unix fallbacks are ignored on Windows
        assertThat(GMExecutableFinder.findExecutable(
                List.of(), null, ";", true, List.of(unixFallback)))
                .isEmpty();

        // Directory candidate checks gm.exe on Windows
        assertThat(GMExecutableFinder.findExecutable(
                List.of(winDir.toString()), null, ";", true, List.of()))
                .contains(gmExe.toAbsolutePath().normalize());
    }

    @Test
    void returnsEmptyWhenNothingMatches() {
        assertThat(GMExecutableFinder.findExecutable(
                List.of(tempDir.resolve("nope/gm").toString()),
                tempDir.toString(),
                ":",
                false,
                List.of(tempDir.resolve("also-nope/gm"))))
                .isEmpty();
    }

    @Test
    void publicServiceOverloads_validateNullsAndHonorExtraCandidates() throws Exception {
        Path customGm = createExecutable(tempDir.resolve("gm-custom"));

        assertThat(GMService.findExecutable(customGm.toString())).contains(customGm.toAbsolutePath().normalize());
        assertThat(GMService.findExecutable(List.of(customGm.toString())))
                .contains(customGm.toAbsolutePath().normalize());
        assertThat(GMService.findExecutable()).isNotNull();

        assertThatThrownBy(() -> GMService.findExecutable((String[]) null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> GMService.findExecutable((List<String>) null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> GMService.findExecutable(Arrays.asList("valid", null)))
                .isInstanceOf(NullPointerException.class);
    }

    private Path createExecutable(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "#!/bin/sh\nexit 0\n");
        assertThat(path.toFile().setExecutable(true)).isTrue();
        return path;
    }
}
