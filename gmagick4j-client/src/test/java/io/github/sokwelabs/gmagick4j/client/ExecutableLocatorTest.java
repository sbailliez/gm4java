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

class ExecutableLocatorTest {

    @TempDir
    Path tempDir;

    @Test
    void extraCandidates_pathAndUnixFallbacks_resolveInOrder() throws Exception {
        Path extraGm = createExecutable(tempDir.resolve("custom/gm"));
        Path pathDir = Files.createDirectories(tempDir.resolve("bin"));
        Path pathGm = createExecutable(pathDir.resolve("gm"));
        Path fallbackGm = createExecutable(tempDir.resolve("fallback/gm"));

        assertThat(ExecutableLocator.findExecutable(
                List.of(extraGm.toString()), pathDir.toString(), ":", false, List.of(fallbackGm)))
                .contains(extraGm.toAbsolutePath().normalize());
        assertThat(ExecutableLocator.findExecutable(
                List.of(tempDir.resolve("custom").toString()), null, ":", false, List.of()))
                .contains(extraGm.toAbsolutePath().normalize());
        assertThat(ExecutableLocator.findExecutable(
                List.of("gm"), pathDir.toString(), ":", false, List.of(fallbackGm)))
                .contains(pathGm.toAbsolutePath().normalize());
        assertThat(ExecutableLocator.findExecutable(
                List.of("", "   ", tempDir.resolve("nope").toString(), "bad\0path"),
                ":bad\0dir:" + pathDir, ":", false, List.of(fallbackGm)))
                .contains(pathGm.toAbsolutePath().normalize());
        assertThat(ExecutableLocator.findExecutable(
                List.of(), null, ":", false, List.of(fallbackGm)))
                .contains(fallbackGm);
        assertThat(ExecutableLocator.findExecutable(
                List.of(), null, ";", true, List.of(fallbackGm)))
                .isEmpty();
    }

    @Test
    void windowsModeAndPublicOverloads_workCorrectly() throws Exception {
        Path winDir = Files.createDirectories(tempDir.resolve("WinGM"));
        Path gmExe = createExecutable(winDir.resolve("gm.exe"));
        Path exactExe = createExecutable(winDir.resolve("mygm.exe"));

        assertThat(ExecutableLocator.findExecutable(
                List.of(), "\" \";\"" + winDir + "\"", ";", true, List.of()))
                .contains(gmExe.toAbsolutePath().normalize());
        assertThat(ExecutableLocator.findExecutable(
                List.of("mygm"), winDir.toString(), ";", true, List.of()))
                .contains(exactExe.toAbsolutePath().normalize());
        assertThat(ExecutableLocator.findExecutable(
                List.of("mygm.exe"), winDir.toString(), ";", true, List.of()))
                .contains(exactExe.toAbsolutePath().normalize());

        Optional<Path> custom = GMClient.findExecutable(exactExe.toString());
        assertThat(custom).contains(exactExe.toAbsolutePath().normalize());
        assertThat(GMClient.findExecutable(List.of(exactExe.toString())))
                .contains(exactExe.toAbsolutePath().normalize());
        assertThat(GMClient.findExecutable()).isNotNull();

        assertThatThrownBy(() -> GMClient.findExecutable((String[]) null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> GMClient.findExecutable((List<String>) null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> GMClient.findExecutable(Arrays.asList("a", null)))
                .isInstanceOf(NullPointerException.class);
    }

    private Path createExecutable(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "#!/bin/sh\nexit 0\n");
        assertThat(path.toFile().setExecutable(true)).isTrue();
        return path;
    }
}
