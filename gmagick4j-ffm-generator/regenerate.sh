#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
INCLUDE_DIR="${GM_INCLUDE_DIR:-}"
if [[ -z "${INCLUDE_DIR}" ]]; then
    for candidate in \
        "/opt/homebrew/include/GraphicsMagick" \
        "/usr/local/include/GraphicsMagick" \
        "/opt/local/include/GraphicsMagick" \
        "/usr/include/GraphicsMagick"; do
        if [[ -d "${candidate}" ]]; then
            INCLUDE_DIR="${candidate}"
            break
        fi
    done
fi

if [[ "${1:-}" == "--docker" ]]; then
    docker build -t gmagick4j-ffm-generator "${SCRIPT_DIR}"
    mkdir -p "${HOME}/.m2"
    exec docker run --rm \
        -u "$(id -u):$(id -g)" \
        -v "${REPO_ROOT}:/workspace" \
        -v "${HOME}/.m2:/tmp/m2" \
        -e MAVEN_CONFIG=/tmp/m2 \
        gmagick4j-ffm-generator \
        bash -c "mvn -Dmaven.repo.local=/tmp/m2/repository -q -pl gmagick4j-ffm-generator compile && java -cp gmagick4j-ffm-generator/target/classes dev.sokwelabs.gmagick4j.ffm.generator.GeneratorMain --include-dir /usr/include/GraphicsMagick --output gmagick4j-ffm/src/main/java"
fi

if [[ -z "${INCLUDE_DIR}" ]]; then
    echo "GraphicsMagick include directory not found. Set GM_INCLUDE_DIR." >&2
    exit 1
fi

"${REPO_ROOT}/mvnw" -f "${REPO_ROOT}/pom.xml" -q -pl gmagick4j-ffm-generator compile
java -cp "${REPO_ROOT}/gmagick4j-ffm-generator/target/classes" \
    dev.sokwelabs.gmagick4j.ffm.generator.GeneratorMain \
    --include-dir "${INCLUDE_DIR}" \
    --output "${REPO_ROOT}/gmagick4j-ffm/src/main/java"
