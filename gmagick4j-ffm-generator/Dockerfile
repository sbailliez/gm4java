FROM eclipse-temurin:25-jdk

RUN apt-get update && apt-get install -y --no-install-recommends \
        clang \
        libgraphicsmagick1-dev \
        maven \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /workspace
