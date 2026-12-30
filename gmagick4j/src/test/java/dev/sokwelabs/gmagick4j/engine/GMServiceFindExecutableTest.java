/*
 * Copyright (c) 2026 the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

class GMServiceFindExecutableTest {

    @TempDir
    Path tempDir;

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
