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
package dev.sokwelabs.gmagick4j.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** A shell script that takes the place of {@code gm} and fails on request. */
final class FakeGm {

    static final String VERSION = "printf 'GraphicsMagick 1.3.50 2026-10-01 Q16\\n'";

    private static final String SCRIPT = """
            #!/bin/sh
            case "$1" in
              version) %s; exit 0 ;;
              batch) ;;
              cat) exec cat ;;
              exit) exit 3 ;;
              refuse-input) exec 0<&-; sleep 0.3; exit 3 ;;
              stderr) printf '%%s\\n' "$2" >&2; exit 1 ;;
              flood-stderr) head -c 100000 /dev/zero | tr '\\0' 'x' >&2; exit 1 ;;
              close-output) exec >&-; exec sleep 30 ;;
              *) exit 9 ;;
            esac
            while [ $# -gt 0 ]; do
              case "$1" in
                -pass) PASS="$2" ;;
                -fail) FAIL="$2" ;;
              esac
              shift
            done
            while IFS= read -r line; do
              name=${line#*\\"}; name=${name%%%%\\"*}
              value=${line#*\\"*\\"*\\"}; value=${value%%\\"*}
              case "$name" in
                exit) exit 0 ;;
                ping) ;;
                print) printf '%%s\\n' "$value" ;;
                lines) printf 'one\\ntwo\\n' ;;
                crlf) printf 'one\\r\\ntwo\\r\\n'; printf '%%s\\r\\n' "$PASS"; continue ;;
                long) head -c "$value" /dev/zero | tr '\\0' 'x'; echo ;;
                fail) printf '%%s\\n' "$value"; echo "$FAIL"; continue ;;
                die) printf 'partial\\n'; exit 1 ;;
                die-lines) printf 'one\\ntwo\\n'; exit 1 ;;
                hang) exec sleep 30 ;;
                child) sleep 30 & echo $! ;;
                stubborn) trap '' TERM; echo ready; echo "$PASS"; while :; do sleep 1; done ;;
              esac
              echo "$PASS"
            done
            """;

    private FakeGm() {
    }

    static Path create(Path directory) throws IOException {
        return create(directory, VERSION);
    }

    /** The {@code version} command runs {@code versionCommand}. */
    static Path create(Path directory, String versionCommand) throws IOException {
        Path script = Files.writeString(directory.resolve("fake-gm"), SCRIPT.formatted(versionCommand));
        if (!script.toFile().setExecutable(true)) {
            throw new IOException("Cannot make " + script + " executable");
        }
        return script;
    }
}
