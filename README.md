# gm4java

GraphicsMagick interactive (`gm batch`) mode Java integration.

Original blog post: http://kennethxu.blogspot.com/2013/03/integrate-java-and-graphicsmagick.html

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
            .input(Path.of("input.png"))
            .resize(300, 300)
            .stripProfiles()
            .quality(85)
            .output(Path.of("output.png"))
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

### Key Safety Features

- **Per-process random batch sentinels** prevent command output containing `OK` or `NG` from desynchronizing pooled connections.
- **Process resource limits & environment forwarding** (`OMP_NUM_THREADS`, `MAGICK_TMPDIR`, `MAGICK_MEMORY_LIMIT`, `MAGICK_MAP_LIMIT`, `MAGICK_DISK_LIMIT`, `MAGICK_PIXELS_LIMIT`, `MAGICK_WIDTH_LIMIT`, `MAGICK_HEIGHT_LIMIT`).
- **Command timeouts** (destroyed off-scheduler on virtual threads) and **bounded stdout buffering** (`maxOutputChars`).
- **Compile-time null safety** via JSpecify `@NullMarked` verified with Error Prone and NullAway.

## Building & Testing

```bash
mvn verify
```

Runs compilation (with Error Prone + NullAway), unit and integration tests, JaCoCo report and coverage gate, source/Javadoc JAR packaging, and Checkstyle. `GMIntegrationTest` runs automatically when `gm` is available on `PATH` and is skipped otherwise.
