# gm4java

[![CI](https://github.com/sbailliez/gm4java/actions/workflows/ci.yml/badge.svg)](https://github.com/sbailliez/gm4java/actions/workflows/ci.yml)

GraphicsMagick interactive (`gm batch`) mode Java integration.

This repository is a modernized fork of [sharneng/gm4java](https://github.com/sharneng/gm4java), originally created by Kenneth Xu. For background on the original design, see the blog post [Integrate Java and GraphicsMagick](http://kennethxu.blogspot.com/2013/03/integrate-java-and-graphicsmagick.html).

## What's New in 2.0 (Modernization)

- **Java 25 & Modern Dependencies**: Targets Java 25 LTS (`maven.compiler.release=25`), replaces EOL Commons Pool 1.6 with Apache Commons Pool 2 (`2.13.1`), updates SLF4J (`2.0.20`), adds `Automatic-Module-Name: org.gm4java`, and migrates tests to JUnit Jupiter 6, Mockito 5 (removing PowerMock), and AssertJ.
- **Backward-Compatible API**: Preserves the original Maven coordinates (`com.sharneng:gm4java`, version `2.0.0-SNAPSHOT`) and existing `org.gm4java.engine.*`, `org.gm4java.engine.support.*`, and optional (`provided`) `org.gm4java.im4java.*` APIs, while adding `AutoCloseable` support, `Duration`-based pool settings, and `GMConnectionPoolConfig.builder()`.
- **Zero-Dependency `GMCommand` Builder**: Fluent builder (`convert`, `identify`, `composite`, `mogrify`, `of`) with image-reading performance helpers (`sizeHint` for JPEG shrink-on-load, `inputFirstFrame` / `inputFrame` for multi-frame formats, `ping`, `stripProfiles`, `limitThreads`) so `im4java` is no longer required.
- **Protocol Hardening & Performance**: Per-process random `-pass`/`-fail` batch sentinels (preventing command output containing `OK`/`NG` from desynchronizing pooled connections), pre-flight validation of GraphicsMagick's 4096-byte UTF-8 batch buffer limit and command safety (unbalanced quotes, control characters, blank/comment lines, `set` built-ins), updated IO error detection for modern GraphicsMagick (`1.3.49+`), buffered process stdin writes, and chunked stdout reading with bounded buffering (`maxOutputChars`).
- **Reliability, Resource Limits & Operability**:
  - Enforced per-command timeouts (`commandTimeout`) with deadlock-free process tree termination on virtual threads.
  - Process recycling by usage count (`evictAfterNumberOfUse`) and wall-clock age (`maxConnectionLifetime`), plus `Cleaner`-based leak reclamation for unclosed `GMConnection` wrappers.
  - GraphicsMagick environment and resource limit forwarding (`OMP_NUM_THREADS`, `MAGICK_TMPDIR`, `MAGICK_MEMORY_LIMIT`, `MAGICK_MAP_LIMIT`, `MAGICK_DISK_LIMIT`, `MAGICK_PIXELS_LIMIT`, `MAGICK_WIDTH_LIMIT`, `MAGICK_HEIGHT_LIMIT`).
  - Operational helpers: `preparePool()`, lightweight `ping`-based `isHealthy()`, `getGraphicsMagickVersion()`, and `getPoolStats()` (`PoolStats`).
- **Quality Gates & CI**: Compile-time null safety via JSpecify `@NullMarked` verified with Error Prone and NullAway, Checkstyle, JaCoCo coverage gates (`>= 90%` line, `>= 80%` branch), real GraphicsMagick integration tests (`GMIntegrationTest`), GitHub Actions CI, and Dependabot.

## Requirements

- **Java 25+**
- **GraphicsMagick** (`gm`) installed and available on `PATH` (or configured via `gmPath(...)` / `setGMPath(...)`)

## Usage

### Pooled service (recommended)

```java
GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
        .maxActive(8)
        .minIdle(2)
        .commandTimeout(Duration.ofSeconds(30))
        .maxConnectionLifetime(Duration.ofHours(1))
        .maxOutputChars(1_048_576)
        .openMpThreads(1)
        .memoryLimit("256MiB")
        .pixelsLimit("100MP")
        .build();

try (PooledGMService service = new PooledGMService(config)) {
    service.preparePool();
    String version = service.getGraphicsMagickVersion();
    boolean healthy = service.isHealthy();

    String info = GMCommand.identify()
            .ping()
            .format("%w %h %m")
            .input(Path.of("input.png"))
            .execute(service);

    GMCommand.convert()
            .sizeHint(300, 300)
            .inputFirstFrame(Path.of("input.jpg"))
            .resize(300, 300)
            .stripProfiles()
            .quality(85)
            .output(Path.of("output.jpg"))
            .execute(service);

    PoolStats stats = service.getPoolStats();
}
```

### Simple (one-shot process) service

```java
try (SimpleGMService service = new SimpleGMService()) {
    GMCommand.convert()
            .input(Path.of("input.png"))
            .resize(300, 300)
            .output(Path.of("output.png"))
            .execute(service);
}
```

### Optional `im4java` compatibility

`org.gm4java.im4java.GMBatchCommand` and `org.gm4java.im4java.GMOperation` remain available for existing integrations when `org.im4java:im4java` is provided on the classpath.

## Building & Testing

```bash
mvn verify
```

Runs compilation (with Error Prone + NullAway), unit and integration tests, JaCoCo report and coverage gate, source/Javadoc JAR packaging, and Checkstyle. `GMIntegrationTest` runs automatically when `gm` is available on `PATH` and is skipped otherwise.

## Credits & License

Originally created by Kenneth Xu as [sharneng/gm4java](https://github.com/sharneng/gm4java).

Licensed under the [Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt).
