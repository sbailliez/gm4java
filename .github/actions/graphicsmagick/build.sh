#!/usr/bin/env bash
# Builds a GraphicsMagick release. Usage: build.sh <version> <install directory>
set -euo pipefail

VERSION="$1"
PREFIX="$2"

case "${VERSION}" in
    1.3.47) SHA256=95fb682dab0206a9db168d065963f4ffdf5a60b0b2a375aca1f4492fb18d0627 ;;
    1.3.50) SHA256=86d0e17c428ca8fbd7a313879831a2d3cd8f62ff436ab906fdec0b9b83a13d8f ;;
    *) echo "No SHA-256 for GraphicsMagick ${VERSION}" >&2; exit 1 ;;
esac

WORK="$(mktemp -d)"
trap 'rm -rf "${WORK}"' EXIT
cd "${WORK}"

curl -fsSL --retry 3 --retry-all-errors --max-time 120 -o gm.tar.xz \
    "https://downloads.sourceforge.net/project/graphicsmagick/graphicsmagick/${VERSION}/GraphicsMagick-${VERSION}.tar.xz"
echo "${SHA256}  gm.tar.xz" | sha256sum -c -
tar -xJf gm.tar.xz --strip-components=1

if ! ./configure --prefix="${PREFIX}" --enable-shared --disable-static --with-quantum-depth=16 \
        --without-x --without-perl > configure.log 2>&1; then
    tail -50 configure.log
    exit 1
fi
make -j"$(nproc)" > make.log 2>&1 || { grep -E "error|undefined" make.log | head -20; tail -20 make.log; exit 1; }
make install > install.log 2>&1 || { tail -50 install.log; exit 1; }
