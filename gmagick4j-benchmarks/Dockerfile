# GraphicsMagick and libvips with the same libjpeg-turbo, for a fair comparison. Build it from the repository root.
# The README has the commands.
FROM ubuntu:26.04
RUN apt-get update -qq \
    && apt-get install -y -qq --no-install-recommends build-essential ca-certificates curl xz-utils pkg-config \
        meson ninja-build openjdk-25-jdk-headless libglib2.0-dev libexpat1-dev libhwy-dev libexif-dev \
        libjpeg-dev libpng-dev libtiff-dev libwebp-dev libfreetype-dev liblcms2-dev libxml2-dev zlib1g-dev

COPY .github/actions/graphicsmagick/build.sh /build-gm.sh
RUN bash /build-gm.sh 1.3.50 /opt/gm

ENV PATH=/opt/gm/bin:/opt/vips/bin:$PATH \
    LD_LIBRARY_PATH=/opt/vips/lib:/opt/gm/lib \
    GMAGICK4J_CORE_LIB=/opt/gm/lib/libGraphicsMagick.so \
    GMAGICK4J_WAND_LIB=/opt/gm/lib/libGraphicsMagickWand.so \
    OMP_NUM_THREADS=1

WORKDIR /vips
RUN curl -fsSL --retry 3 -o vips.tar.xz \
        https://github.com/libvips/libvips/releases/download/v8.19.0/vips-8.19.0.tar.xz \
    && echo "a2eb91459bd12bbe25c5a76e186efb410f56291bec4b8939a40f80228c153464  vips.tar.xz" | sha256sum -c - \
    && tar -xJf vips.tar.xz --strip-components=1 \
    && meson setup build --prefix=/opt/vips --libdir=lib --buildtype=release -Dintrospection=disabled -Dmodules=disabled \
    && ninja -C build install

# The gm and vips commands must use the same JPEG library.
RUN test "$(ldd /opt/gm/lib/libGraphicsMagick.so | grep -o '/.*libjpeg[^ ]*')" \
       = "$(ldd /opt/vips/lib/libvips.so | grep -o '/.*libjpeg[^ ]*')"
