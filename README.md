# gmagick4j

[![CI](https://github.com/sbailliez/gm4java/actions/workflows/ci.yml/badge.svg)](https://github.com/sbailliez/gm4java/actions/workflows/ci.yml)

GraphicsMagick interactive (`gm batch`) mode Java integration.

gmagick4j is derived from [sharneng/gm4java](https://github.com/sharneng/gm4java), originally created by Kenneth Xu. For background on the original design, see the blog post [Integrate Java and GraphicsMagick](http://kennethxu.blogspot.com/2013/03/integrate-java-and-graphicsmagick.html).

## Modules

This repository publishes Maven artifacts under `dev.sokwelabs:gmagick4j-parent`:

- **`dev.sokwelabs:gmagick4j-client`** (`gmagick4j-client/`) — Standalone **zero-runtime-dependency** Java 25 GraphicsMagick client (only `org.jspecify:jspecify` compile annotations; uses JDK `System.Logger`, no `commons-pool2`, no `slf4j-api`, no `im4java`).
- **`dev.sokwelabs:gmagick4j`** (`gmagick4j/`) — Pooled and one-shot services with the gm4java 1.x API under new package names: `dev.sokwelabs.gmagick4j.engine.*`, `dev.sokwelabs.gmagick4j.engine.support.*` (Apache Commons Pool 2), and optional (`provided`) `dev.sokwelabs.gmagick4j.im4java.*`.
- **`dev.sokwelabs:gmagick4j-ffm`** (`gmagick4j-ffm/`) — In-process Java 25 FFM bindings directly to `libGraphicsMagickWand` (opaque handle ABI across Q8/Q16/Q32 builds).
- **`dev.sokwelabs:gmagick4j-ffm-generator`** (`gmagick4j-ffm-generator/`) — Build-time Clang JSON AST code generator for `gmagick4j-ffm`.
- **`dev.sokwelabs:gmagick4j-benchmarks`** (`gmagick4j-benchmarks/`) — JMH benchmark suite comparing `GMClient` (batch and streaming), `GMFfm`, and optional `vips-ffm`.

## What's New in 2.0 (Modernization)

- **Java 25 & Modern Dependencies**: Targets Java 25 LTS (`maven.compiler.release=25`), replaces EOL Commons Pool 1.6 with Apache Commons Pool 2 (`2.13.1`), updates SLF4J (`2.0.20`), adds `Automatic-Module-Name: dev.sokwelabs.gmagick4j`, and migrates tests to JUnit Jupiter 6, Mockito 5 (removing PowerMock), and AssertJ.
- **gm4java 1.x API under New Names**: Keeps the classes and methods of gm4java 1.x in `dev.sokwelabs.gmagick4j.engine.*`, `dev.sokwelabs.gmagick4j.engine.support.*`, and optional (`provided`) `dev.sokwelabs.gmagick4j.im4java.*` APIs, while adding `AutoCloseable` support, `Duration`-based pool settings, and `GMConnectionPoolConfig.builder()`.
- **Zero-Dependency `GMCommand` Builder**: Fluent builder (`convert`, `identify`, `composite`, `mogrify`, `of`) with image-reading performance helpers (`sizeHint` for JPEG shrink-on-load, `inputFirstFrame` / `inputFrame` for multi-frame formats, `ping`, `stripProfiles`, `limitThreads`), format-prefixed I/O (`input(format, ...)`, `output(format, ...)`, `outputInfo()`), crop/trim/composite/GIF helpers, and per-command `timeout(Duration)` so `im4java` is no longer required.
- **Protocol Hardening & Performance**: Per-process random `-pass`/`-fail` batch sentinels (preventing command output containing `OK`/`NG` from desynchronizing pooled connections), pre-flight validation of GraphicsMagick's 4096-byte UTF-8 batch buffer limit and command safety (unbalanced quotes, control characters, blank/comment lines, `set` built-ins), updated IO error detection for modern GraphicsMagick (`1.3.49+`), buffered process stdin writes, and chunked stdout reading with bounded buffering (`maxOutputChars`).
- **Reliability, Resource Limits & Operability**:
  - Enforced per-command timeouts (`commandTimeout` and per-command `timeout(Duration)` overrides) with typed `GMTimeoutException` / `GMOutputLimitExceededException` failures and deadlock-free process tree termination on virtual threads.
  - Process recycling by usage count (`evictAfterNumberOfUse`) and wall-clock age (`maxConnectionLifetime`), graceful `gm batch` `exit` teardown on healthy idle/recycled processes, plus `Cleaner`-based leak reclamation for unclosed `GMConnection` wrappers.
  - GraphicsMagick environment and resource limit forwarding (`OMP_NUM_THREADS`, `MAGICK_TMPDIR`, `MAGICK_LIMIT_MEMORY`, `MAGICK_LIMIT_MAP`, `MAGICK_LIMIT_DISK`, `MAGICK_LIMIT_PIXELS`, `MAGICK_LIMIT_WIDTH`, `MAGICK_LIMIT_HEIGHT`).
  - Operational helpers: `GMService.findExecutable(...)`, `GMExecutionListener` telemetry callbacks, `preparePool()`, lightweight `ping`-based `isHealthy()`, `getGraphicsMagickVersion()`, and `getPoolStats()` (`PoolStats`).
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

### Modern Client API (`dev.sokwelabs:gmagick4j-client` / `dev.sokwelabs.gmagick4j.client`)

For new Java 25 code, depend directly on `dev.sokwelabs:gmagick4j-client` — zero third-party runtime dependencies (`commons-pool2`, `slf4j-api`, and `im4java` are not pulled in):

- **RSS-aware bulkhead worker pool**: separate fast lane (`identify`) and slow lane (transforms), `maxWorkerRssBytes` recycling (reading `/proc/<pid>/status` on Linux, `ps` fallback on macOS), use-count/lifetime recycling, and permit-bounded async virtual-thread warm-up.
- **Single-decode multi-output pipelines (`GMPipeline` / `client.pipeline(source)...execute()`)**: decodes the source once and emits multiple variants via `-write` (3–5× faster variant generation).
- **Streaming pipes**: `byte[]` and `InputStream`/`OutputStream` overloads run `gm ... -` with virtual-thread stdin/stderr pumping and bounded stdout/stderr buffers. No temporary file is used, except for HEIF and AVIF input, which some GraphicsMagick versions cannot read from stdin. That file goes to `tempDirectory` and is deleted after the command.
- **HEIF and AVIF orientation**: GraphicsMagick applies the container rotation during the decode but keeps the EXIF orientation. The client resets it (`-orient TopLeft`), so the output is upright with or without `autoOrient()`. This needs the detected format, so `sniffInputs(false)` disables it for file paths. GraphicsMagick cannot write HEIF or AVIF: set `outputFormat`.
- **Magic-byte pre-sniffer (`ImageSniffer`)**: rejects disguised SVG/PDF/PostScript/HTML/XML/MVG payloads before invoking `gm`, auto-prefixes `format:/path`, defaults single-frame ops to `[0]`, and injects a `-size` shrink-on-load hint for a JPEG that is larger than 2 times its resize targets (`resize`, `resizeWidth`, `resizeHeight`, `thumbnail`). `crop`, `trim`, `border`, `extent`, a raw option, or an output before the first resize prevents the hint, because these use the full-size pixels.
- **EXIF orientation & typed metadata**: `ImageMetadata` parses `width`, `height`, `format`, `rawFormat`, `frames`, `imageClass`, `orientation` (`ImageOrientation`), `isAnimated()`, `orientedWidth()`, and `orientedHeight()`.
- **Telemetry & executable discovery**: `ClientExecutionListener` callbacks on `FAST`, `SLOW`, and `STREAMING` lanes, plus zero-process `GMClient.findExecutable(...)`.
- **Immutable recipes (`GMRecipe`) & sealed `GMResult`**: thread-safe reusable recipes and exhaustive Java 25 pattern matching (`Ok`, `InvalidImage`, `TimedOut`, `ResourceLimitExceeded`, `Failed`).

```java
GMClientConfig clientConfig = GMClientConfig.builder()
        .fastLaneWorkers(2)
        .slowLaneWorkers(4)
        .maxWorkerRssBytes(256L * 1024 * 1024)
        .memoryLimit("256MiB")
        .executionListener(event -> System.out.println(event.lane() + " " + event.operation() + " " + event.duration()))
        .build();

GMRecipe thumb = GMRecipe.builder()
        .autoOrient()
        .strip()
        .resize(300, 300)
        .quality(85)
        .outputFormat(ImageFormat.JPEG)
        .build();

try (GMClient client = GMClient.create(clientConfig)) {
    ImageMetadata meta = client.identify(source).orElseThrow();
    int displayWidth = meta.orientedWidth();
    byte[] thumbBytes = client.transform(sourceBytes, thumb).orElseThrow();

    client.pipeline(source)
            .autoOrient().strip()
            .resize(1600, 1600).write(ImageFormat.JPEG, large)
            .resize(800, 800).write(ImageFormat.WEBP, medium)
            .resize(300, 300).write(ImageFormat.WEBP, small)
            .execute()
            .orElseThrow();

    ClientStats stats = client.stats();
}
```

### Optional `im4java` compatibility

`dev.sokwelabs.gmagick4j.im4java.GMBatchCommand` and `dev.sokwelabs.gmagick4j.im4java.GMOperation` remain available for existing integrations when `org.im4java:im4java` is provided on the classpath.

## Building & Testing

```bash
./mvnw verify
```

Runs compilation (with Error Prone + NullAway), unit and integration tests, JaCoCo report and coverage gate, source/Javadoc JAR packaging, and Checkstyle. `GMIntegrationTest` runs automatically when `gm` is available on `PATH` (or via `GMService.findExecutable()`) and is skipped otherwise. Opt-in `@Tag("soak")` stress and leak tests are excluded from the default build.

To run the soak and leak verification suite against a real `gm` binary (checking OS process leaks, open file descriptors, thread leaks, deadlocks, pool permit preservation, `Cleaner` leak reclamation, timeouts, and cross-request desync):

```bash
# Run only the soak & leak tests
./mvnw test -Psoak -Dgroups=soak

# Run the full build including soak & leak tests
./mvnw verify -Psoak
```

A scheduled weekly (and manually triggerable) GitHub Actions workflow ([`.github/workflows/soak.yml`](.github/workflows/soak.yml)) runs `./mvnw -B verify -Psoak`.

## Detailed Feature Reference

### `GMCommand` Fluent Builder

`dev.sokwelabs.gmagick4j.engine.GMCommand` provides a zero-dependency fluent API for building GraphicsMagick batch commands without requiring `im4java`. Instances are mutable and not thread-safe—create a fresh builder per command.

- **Factory methods**:
  - `GMCommand.convert()` — `convert` subcommand
  - `GMCommand.identify()` — `identify` subcommand
  - `GMCommand.composite()` — `composite` subcommand
  - `GMCommand.mogrify()` — `mogrify` subcommand
  - `GMCommand.of(String subcommand)` — any non-blank GraphicsMagick subcommand
- **General argument & option methods**:
  - `arg(String)` / `args(String...)` — append raw arguments (null-checked)
  - `flag(String)` — append a single non-blank flag (for example `"-ping"`)
  - `option(String, String)` — append an option name (non-blank) and value (may be empty, must be non-null)
  - `input(Path)` / `input(File)` and `input(String format, Path|File)` — append an input image path (with optional explicit format prefix such as `png:/path/file` for untrusted paths)
  - `output(Path)` / `output(File)`, `output(String format, Path|File)`, and `outputInfo()` (`info:-`) — append an output image path (optionally format-prefixed) or write formatted metadata to stdout
  - `format(String)` — append `-format <format>`
  - `resize(int width, int height)`, `resize(int width, int height, String modifier)` (for example `">"` or `"^"`), `resizeWidth(int)`, `resizeHeight(int)`, `resize(String geometry)`, and `thumbnail(int, int)`
  - `autoOrient()`, `strip()`, `crop(int w, int h, int x, int y)`, `background(String)`, `gravity(String)`, `extent(int w, int h[, int x, int y])`, `trim()`, `borderColor(String)`, `border(int w, int h)`
  - `fuzz(double value, boolean percent)`, `transparent(String)`, `noDither()` (`+dither`), `colors(int)`, `colorspace(String)`, `interlace(String)`, `compose(String)`, `geometry(String)`, `coalesce()`, `deconstruct()`, `define(String key, String value)`
  - `quality(double)` — append `-quality <value>` (must be finite and in `[0.0, 100.0]`)
  - `stripProfiles()` — append `+profile *`
  - `limitThreads(int)` — append `-limit threads <threads>` (must be positive)
  - `timeout(Duration)` — set a per-command timeout override used by `execute(GMExecutor)` (zero or negative disables timeout for that command)
- **Image-reading performance helpers**:
  - `sizeHint(int width, int height)` — append `-size <width>x<height>` (both must be positive). Place **before** `input(...)` / `inputFirstFrame(...)` to enable JPEG shrink-on-load during decoding.
  - `inputFirstFrame(Path)` / `inputFirstFrame(File)` — append `<path>[0]` so multi-frame formats (GIF, animated WebP, TIFF, PDF) decode only the first frame.
  - `inputFrame(Path, int frameIndex)` / `inputFrame(File, int frameIndex)` — append `<path>[<frameIndex>]` for a zero-based frame index (`>= 0`).
  - `ping()` — append `-ping` for header-only `identify` calls that avoid decoding full pixel buffers.
- **Inspection & execution**:
  - `toCommandList()` — returns an immutable `List<String>` copy of the command and its arguments.
  - `execute(GMExecutor)` / `execute(GMExecutor, Duration)` — executes the command against any `GMService` or `GMConnection` (with optional explicit timeout override) and returns GraphicsMagick's output.

### Pool & Service Configuration

`GMConnectionPoolConfig.builder()` creates a fluent builder whose `build()` returns an isolated copy of the configuration. All legacy getters and millisecond-based setters remain available alongside `Duration`-based equivalents.

| Setting (Builder / Setter) | Category | Behavior & Notes |
| --- | --- | --- |
| `maxActive(int)` | Sizing | Maximum total borrowed + idle `GMConnection`s managed by the pool; negative means unlimited. |
| `maxIdle(int)` | Sizing | Maximum idle connections kept in the pool; negative means unlimited. |
| `minIdle(int)` | Sizing | Minimum idle connections maintained by `preparePool()` and the idle evictor. |
| `whenExhaustedAction(WhenExhaustedAction)` | Exhaustion | `BLOCK` (default), `FAIL` (throw `NoSuchElementException`), or deprecated `GROW` (maps to `maxTotal = -1`, `blockWhenExhausted = false`). |
| `maxWait(Duration)` / `setMaxWait(long)` | Exhaustion | `Duration` semantics: negative blocks indefinitely, `Duration.ZERO` fails immediately. Legacy `setMaxWait(long)` treats `<= 0` as blocking indefinitely (preserving Commons Pool 1 behavior). |
| `lifo(boolean)` | Queuing | Whether idle connections are borrowed in LIFO order. |
| `testOnGet(boolean)` | Validation | Validates connections (`isHealthy()` and `ping`) before returning from `getConnection()`. |
| `testOnReturn(boolean)` | Validation | Validates connections when returned to the pool. |
| `testWhileIdle(boolean)` | Validation | Validates idle connections during evictor runs. |
| `timeBetweenEvictionRuns(Duration)` | Eviction | Interval between background idle eviction runs (non-positive disables the evictor). |
| `numTestsPerEvictionRun(int)` | Eviction | Maximum idle connections examined per eviction run. |
| `minEvictableIdleDuration(Duration)` | Eviction | Minimum idle time before an idle connection is eligible for eviction. |
| `softMinEvictableIdleDuration(Duration)` | Eviction | Minimum idle time before soft eviction (preserving at least `minIdle` connections). |
| `gmPath(String)` / `gmPath(Path)` | Lifecycle | Path to the `gm` executable (default: `"gm"`). When left at the default `"gm"`, automatically falls back via `GMService.findExecutable()` if `"gm"` fails to launch. Calling `setGMPath(...)` on a live pool also clears idle connections created with the old path. |
| `evictAfterNumberOfUse(int)` | Lifecycle | Maximum executed commands before recycling a process (`<= 0` disables; default `0`). Evaluated on borrow/return. |
| `maxConnectionLifetime(Duration)` | Lifecycle | Maximum wall-clock age of a process before recycling (zero/negative disables). |
| `commandTimeout(Duration)` | Safety | Maximum duration a single command may run before its process is destroyed (zero/negative disables). |
| `maxOutputChars(int)` | Safety | Maximum stdout characters buffered per command (`0` = unlimited; must be `>= 0`). |
| `jmxEnabled(boolean)` | Monitoring | Enables or disables Commons Pool 2 JMX registration (default: `false`, unlike Commons Pool 2's own default). |
| `executionListener(GMExecutionListener)` | Monitoring | Zero-dependency callback receiving `(command, borrowWait, executionDuration, outcome)` after each command (default: `GMExecutionListener.NOOP`). Exceptions thrown by listeners are swallowed. |

`SimpleGMService` also supports `setGMPath(String)` / `setGMPath(Path)`, `getGraphicsMagickVersion()`, `setCommandTimeout(Duration)`, `setMaxOutputChars(int)`, `setEnvironment(Map<String, String>)`, and `putEnvironment(String, String)` for one-shot process execution.

### Process Resource Limits & Environment Forwarding

Extra environment variables configured on `GMConnectionPoolConfig` (or `SimpleGMService`) are passed to spawned GraphicsMagick processes:

| Builder / Setter | Environment Variable | Notes |
| --- | --- | --- |
| `openMpThreads(int)` | `OMP_NUM_THREADS` | Must be positive. Setting `1` is recommended for pooled services to avoid thread oversubscription across worker processes. |
| `tempDirectory(Path)` | `MAGICK_TMPDIR` | Directory for GraphicsMagick temporary pixel-cache files. |
| `memoryLimit(String)` | `MAGICK_LIMIT_MEMORY` | Memory limit specification (for example `"256MiB"`). |
| `mapLimit(String)` | `MAGICK_LIMIT_MAP` | Memory-map limit specification (for example `"512MiB"`). |
| `diskLimit(String)` | `MAGICK_LIMIT_DISK` | Disk cache limit specification (for example `"1GiB"`). |
| `pixelsLimit(String)` | `MAGICK_LIMIT_PIXELS` | Pixel count limit specification (for example `"100MP"`). |
| `widthLimit(String)` | `MAGICK_LIMIT_WIDTH` | Image width limit specification (for example `"10KP"`). |
| `heightLimit(String)` | `MAGICK_LIMIT_HEIGHT` | Image height limit specification (for example `"10KP"`). |
| `environment(String, String)` | Custom | Adds or updates a single environment variable. |
| `environment(Map<String, String>)` | Custom | On `Builder`, **merges** into existing variables without clearing previously set limits. On `GMConnectionPoolConfig` and `SimpleGMService`, `setEnvironment(Map)` **replaces** the map. |

### Timeouts, Bounded Output & Process Lifecycle

- **Command timeouts (`commandTimeout` & per-command overrides)**: Scheduled on a shared daemon `ScheduledThreadPoolExecutor` (`gmagick4j-command-timeout`). Individual calls can override the default timeout via `GMCommand.timeout(Duration)` or `GMExecutor.execute(List<String>, Duration)`. When a command exceeds its deadline, process-tree destruction is offloaded to a virtual thread (`gmagick4j-destroy`) so it never deadlocks against a blocked reader or stalls the scheduler, and the caller receives a `GMTimeoutException` (subclass of `GMServiceException` exposing `getTimeout()`).
- **Bounded stdout buffering (`maxOutputChars`)**: When enabled, stdout is read via an 8 KiB chunked reader with incremental sentinel matching so oversized output cannot cause unbounded heap growth. Exceeding `maxOutputChars` trims buffers, destroys the process, and throws `GMOutputLimitExceededException` (subclass of `GMServiceException` exposing `getMaxOutputChars()`).
- **Graceful teardown, recycling & leak reclamation**: Healthy idle/recycled processes are asked to `exit` cleanly before falling back to `SIGTERM`/`SIGKILL` so GraphicsMagick can remove its own temp files. Processes are recycled when they exceed `evictAfterNumberOfUse` or `maxConnectionLifetime`. Connections borrowed via `PooledGMService.getConnection()` should always be closed with try-with-resources; if a wrapper is leaked and garbage-collected, a `Cleaner` reclaims the underlying pooled connection on a virtual thread (`gmagick4j-leak-reclaim`) so pool slots and OS processes are not pinned indefinitely.
- **Version detection**: `GMProcessFactoryImpl` detects the installed GraphicsMagick version once per factory with a 10-second timeout and automatically omits the legacy `-safe-mode on` flag on GraphicsMagick `1.3.22` and later.

### Batch Protocol Hardening

- **Random per-process sentinels**: Each spawned `gm batch` process is configured with unique `-pass __GMAGICK4J_OK_<32hex>__` and `-fail __GMAGICK4J_NG_<32hex>__` tokens, preventing image metadata or stdout containing literal `OK` or `NG` from desynchronizing pooled connections.
- **Pre-flight command validation**: Before writing to GraphicsMagick's stdin pipe (so invalid commands never poison or desync a pooled connection), `BasicGMConnection` validates and rejects with `IllegalArgumentException`:
  - blank commands or empty command lists
  - `#` comment lines and `set` built-in commands (which can alter batch protocol state)
  - NUL (`\0`) characters in commands or arguments
  - raw `\n` / `\r` line breaks in the raw command string
  - unbalanced double quotes in the raw command string
  - serialized lines exceeding GraphicsMagick's **4096-byte UTF-8** batch command-line buffer (including line terminator)
- **Exception semantics**:
  - `IOException` — GraphicsMagick IO errors, matching both legacy (`].`) and modern GraphicsMagick (`1.3.49+`) error formats such as `Unable to open file (`, `Unable to access `, `Unable to read `, and `Unable to write `.
  - `GMException` — non-IO errors reported by GraphicsMagick via the fail sentinel.
  - `GMServiceException` — communication failures, unexpected EOF, or closed connections.
    - `GMTimeoutException` — thrown when a command exceeds its effective timeout (`getTimeout()`).
    - `GMOutputLimitExceededException` — thrown when output exceeds `maxOutputChars` (`getMaxOutputChars()`).

### Executable Discovery (`GMService.findExecutable`)

`GMService` provides zero-process filesystem discovery helpers to locate GraphicsMagick without spawning probe subprocesses:

- `GMService.findExecutable()` — searches `PATH`, then standard Unix installation directories (`/opt/homebrew/bin/gm`, `/usr/local/bin/gm`, `/usr/bin/gm`, `/opt/local/bin/gm`) on non-Windows platforms.
- `GMService.findExecutable(String... extraCandidates)` / `GMService.findExecutable(List<String> extraCandidates)` — checks `extraCandidates` first before falling back to `PATH` and standard Unix directories. Each candidate may be an executable file path, a directory containing `gm` (or `gm.exe` on Windows), or a bare executable name resolved against `PATH`. Blank, missing, or non-executable entries are skipped; null arrays, lists, or elements throw `NullPointerException`.

Returns `Optional<Path>` (empty if not found), which can be passed directly to `GMConnectionPoolConfig.builder().gmPath(path)` or `setGMPath(path)`:

```java
Path gmPath = GMService.findExecutable("/custom/gm/bin/gm")
        .orElseThrow(() -> new IllegalStateException("GraphicsMagick 'gm' not found"));
GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
        .gmPath(gmPath)
        .build();
```

When `gmPath` is left at its default (`"gm"`), `GMProcessFactoryImpl` automatically falls back to `GMService.findExecutable()` if launching `"gm"` directly fails (for example, in IDEs or services whose `PATH` omits `/opt/homebrew/bin` or `/usr/local/bin`). Explicit non-default `gmPath` values never fall back.

### Operability, Health Checks & Metrics

- **`preparePool()`** (`PooledGMService`): Eagerly verifies and caches the installed GraphicsMagick version and pre-populates the pool up to `minIdle`.
- **`isHealthy()`** (`GMService` / `PooledGMService`): Checks connectivity via `ping`. In `PooledGMService`, this lightweight `ping` does **not** increment `evictAfterNumberOfUse`.
- **`getGraphicsMagickVersion()`** (`PooledGMService` / `SimpleGMService`): Returns the detected version string (for example `"1.3.49"`).
- **Direct counters** (`PooledGMService`): `getNumActive()`, `getNumIdle()`, and `getNumWaiters()`.
- **`getPoolStats()`** (`PooledGMService`): Returns an immutable `PoolStats` record with:
  - `numActive` (`int`) — connections currently borrowed
  - `numIdle` (`int`) — connections currently idle
  - `numWaiters` (`int`) — estimated threads waiting to borrow
  - `createdCount` (`long`) — total connections created
  - `borrowedCount` (`long`) — total connections borrowed
  - `returnedCount` (`long`) — total connections returned
  - `destroyedCount` (`long`) — total connections destroyed
  - `meanBorrowWaitDuration` (`Duration`) — mean borrow wait time

### Null Safety & Upgrading from 1.x

All three public packages (`dev.sokwelabs.gmagick4j.engine`, `dev.sokwelabs.gmagick4j.engine.support`, and `dev.sokwelabs.gmagick4j.im4java`) are annotated with JSpecify `@NullMarked` and checked at compile time with Error Prone and NullAway.

When upgrading from gm4java `1.x`:

1. Replace the dependency `com.sharneng:gm4java` with `dev.sokwelabs:gmagick4j`.
2. Replace the package prefix `org.gm4java` with `dev.sokwelabs.gmagick4j` in the imports.
3. Upgrade runtime and build toolchain to **Java 25+**.
4. Replace any transitive expectations of EOL `commons-pool:1.6` with **Apache Commons Pool 2** (`org.apache.commons:commons-pool2:2.13.1`).
5. Prefer try-with-resources: both `GMService` and `GMConnection` extend `AutoCloseable`.
6. Note that JMX is **disabled by default** (`jmxEnabled(true)` to opt in), and `WhenExhaustedAction.GROW` is deprecated.
7. `org.im4java:im4java` is now `<scope>provided</scope>`—add it explicitly only if you use `dev.sokwelabs.gmagick4j.im4java.*`, or migrate to `GMCommand`.

## In-Process FFM Bindings (`gmagick4j-ffm`)

`gmagick4j-ffm` provides Java 25 Foreign Function & Memory (FFM) bindings directly to `libGraphicsMagickWand` (opaque handle ABI — safe across Q8/Q16/Q32 builds) plus the minimal core lifecycle/resource API.

### When to Choose `gmagick4j-ffm` vs `gmagick4j-client`

- **Use `gmagick4j-client` (default)** for untrusted internet uploads: subprocess isolation ensures a malformed-image crash (`SIGSEGV`/`abort`) in a C image codec never takes down your JVM.
- **Use `gmagick4j-ffm`** for high-throughput, zero-temp-file, zero-subprocess processing of trusted or pre-validated images.

### JVM Flag & Library Discovery

Because FFM calls native code, run Java 25 with:

```bash
--enable-native-access=dev.sokwelabs.gmagick4j.ffm
# or when running on the classpath / unnamed module:
--enable-native-access=ALL-UNNAMED
```

`gmagick4j-ffm` needs GraphicsMagick **1.3.47 or later**. With an older library, `GMFfm.isAvailable()` is `false` and `GMFfm.run(...)` throws `GMFfmUnavailableException` with the version it found. The packages of Ubuntu 24.04 and 26.04 and of Debian 12 and 13 are too old, including the `1.4 snapshot` of Debian 13. `gmagick4j` and `gmagick4j-client` have no such limit.

`NativeBindings` automatically searches standard macOS Homebrew/MacPorts and Linux multiarch directories, and detects builds compiled with `--enable-symbol-prefix` (`Gm*`-prefixed symbols). Override library paths explicitly via:

- System properties: `-Dgmagick4j.ffm.libpath.core=/path/to/libGraphicsMagick.{so,dylib}` and `-Dgmagick4j.ffm.libpath.wand=/path/to/libGraphicsMagickWand.{so,dylib}`
- Environment variables: `GMAGICK4J_CORE_LIB` and `GMAGICK4J_WAND_LIB`

### Usage Example

```java
// Initialize once (uses MAGICK_OPT_NO_SIGNAL_HANDER to preserve HotSpot signal handlers
// and defaults ThreadsResource=1 to prevent OpenMP oversubscription)
byte[] thumb = GMFfm.run(session -> {
    MagickWand root = session.readBytes(sourcePng)   // ImageSniffer pre-flight check enabled by default
            .strip()
            .autoOrient(OrientationType.TOP_LEFT);

    // Single-decode multi-variant fan-out via cloneWand()
    byte[] hero = root.cloneWand()
            .resize(1600, 1600, FilterType.LANCZOS, 1.0)
            .setCompressionQuality(85)
            .writeBytes("JPEG");

    return root.cloneWand()
            .resize(300, 300, FilterType.LANCZOS, 1.0)
            .writeBytes("PNG");
});
```

For a small output from a large JPEG, use `readBytesForResize`. It decodes at a reduced size of at least 2 times the output, and it also runs `ImageSniffer`:

```java
byte[] thumb = GMFfm.run(session -> session.readBytesForResize(photo, 300, 225)
        .resize(300, 225, FilterType.LANCZOS, 1.0)
        .writeBytes("JPEG"));
```

`session.identify(byte[])` reads only the header of a JPEG, PNG, HEIC, or AVIF, so it does not find damaged pixel data. It decodes other formats.

Every `MagickWand`, `PixelWand`, and `DrawingWand` is deterministically bound to the session's `Arena.ofConfined()`, ensuring native memory is released when `GMFfm.run(...)` exits (and enforcing thread confinement). Call `session.allowUntrustedInput()` only if you explicitly need to bypass `ImageSniffer` format checks.

### Regenerating Bindings (`gmagick4j-ffm-generator`)

The generated layers (`dev.sokwelabs.gmagick4j.ffm.raw`, `dev.sokwelabs.gmagick4j.ffm.enums`, and `*Base` classes in `dev.sokwelabs.gmagick4j.ffm.wand`) are committed to the repository so normal builds do not require `clang` or `jextract`. On the module path, the `raw` package is not exported. To upgrade GraphicsMagick versions or promote additional Wand functions from `wand-api-manifest.json` into fluent wrapper methods:

```bash
./gmagick4j-ffm-generator/regenerate.sh           # local clang + GM headers
./gmagick4j-ffm-generator/regenerate.sh --docker  # pinned Debian container build
```

## Benchmarks (`gmagick4j-benchmarks`)

The `gmagick4j-benchmarks` module provides a JMH suite covering four workloads — `Identify`, `Resize`, `FanOut`, and `Concurrency` (1/4/8 threads) — comparing `GMClient` (warm `gm batch` and zero-temp-file streaming), `GMFfm`, and optional `vips-ffm` (`com.lopcode.vips-ffm:vips-ffm-core:1.11.2`).

### Running the Suite

`vips-ffm` benchmarks live in separate classes, so GM-only runs never load `libvips` and normal Maven builds never require `libvips-dev`:

```bash
./mvnw -pl gmagick4j-benchmarks -am package -DskipTests
java --enable-native-access=ALL-UNNAMED \
  -cp "gmagick4j-benchmarks/target/classes:$(cat gmagick4j-benchmarks/target/runtime.classpath)" \
  dev.sokwelabs.gmagick4j.benchmarks.BenchmarkRunner --quick
```

Supported runner modes:

- `--quick` — GM-only 4-workload quick suite (no `libvips` required)
- `--quick-vips` (or `--quick --with-vips`) — full 3-way comparison (`GMClient` vs `GMFfm` vs `vips-ffm`)
- `--vips-only` — `vips-ffm` workloads only (automatically locates macOS Homebrew dylibs in `/opt/homebrew/lib` or `/usr/local/lib`)
- Any standard JMH arguments (for example `IdentifyBenchmark -f 1 -wi 2 -i 3`)

### Comparison with `vips-ffm`

Use Linux for this comparison. Homebrew links libvips to `mozjpeg` and GraphicsMagick to `jpeg-turbo`, so on macOS you also compare two JPEG libraries. The `Dockerfile` builds GraphicsMagick 1.3.50 and libvips 8.19.0 with the same libjpeg-turbo:

```bash
./mvnw -pl gmagick4j-benchmarks -am package -DskipTests
docker build -t gmagick4j-benchmarks -f gmagick4j-benchmarks/Dockerfile .
docker run --rm -v "$PWD/gmagick4j-benchmarks/target:/work:ro" -w /work gmagick4j-benchmarks \
  java --enable-native-access=ALL-UNNAMED -cp "classes:lib/*" \
  dev.sokwelabs.gmagick4j.benchmarks.BenchmarkRunner --quick-vips
```

The two engines do the same work:

- The source is the same JPEG (`Q=90`, 4:2:0, with noise). The 12 MP file has 3.2 MB.
- The decoder reduces the image to the same size: 1000x750 for the 12 MP image, no reduction for 800x600.
- The filter is `Lanczos` / `Lanczos3`. The output is `Q=85`, 4:2:0, with no metadata and with optimized Huffman tables.
- The output files differ by 2 bytes or less, and the images agree with a PSNR of 45 dB or more.
- One thread does one operation: `OMP_NUM_THREADS=1` and `vips_concurrency_set(1)`. To change it, set `-Dbenchmark.threadsPerOperation` and `OMP_NUM_THREADS` to the same value.
- The operation cache of libvips is off, because each benchmark uses the same image again.

### Results

JDK 25, Ubuntu 26.04 in Docker on an Apple M5 Pro (18 CPUs), 2 forks of 3 iterations. CPU and memory include the `gm` processes. Memory is the peak (PSS) above an idle JVM.

#### 1. `identify` (time for one image, lower is better)

| Input | Size | `GMClient` | `GMFfm` | `vips-ffm` |
|---|---|---:|---:|---:|
| `Path` | `800x600` | 0.04 ms | **0.01 ms** | 0.04 ms |
| `Path` | `4000x3000` | 0.04 ms | **0.01 ms** | 0.04 ms |
| `byte[]` | `800x600` | 1.52 ms | **0.01 ms** | 0.02 ms |
| `byte[]` | `4000x3000` | 1.53 ms | **0.07 ms** | 0.08 ms |

#### 2. `byte[]` to a 300x225 `byte[]` (time for one image, lower is better)

| Path | `800x600` | `4000x3000` |
|---|---:|---:|
| `GMClient` batch + temp files | 5.25 ms | 30.4 ms |
| `GMClient` streaming | 7.56 ms | 33.4 ms |
| `GMFfm` `readBytesForResize` | 5.16 ms | 28.3 ms |
| `vips-ffm` `thumbnailBuffer` | **2.64 ms** | **24.0 ms** |
| `GMFfm` full decode | 5.16 ms | 102.1 ms |
| `vips-ffm` full decode | **2.57 ms** | **35.7 ms** |

#### 3. `4000x3000` to 1600, 800, and 300 pixels (time for the 3 images, lower is better)

| Strategy | `GMClient` | `GMFfm` | `vips-ffm` |
|---|---:|---:|---:|
| One decode | 156.0 ms | 156.8 ms | **57.5 ms** |
| One decode for each size | 213.1 ms | 216.6 ms | **101.3 ms** |
| Memory, one decode | 184 MiB | 181 MiB | **103 MiB** |

#### 4. Many threads, each makes 300x225 images (images per second, higher is better)

| Source | Implementation | 1 thread | 4 threads | 8 threads | CPU per image, 1 / 8 threads | Memory, 8 threads |
|---|---|---:|---:|---:|---:|---:|
| `800x600` | `GMClient` batch | 188 | 736 | **1,261** | 5.5 / 6.5 ms | 158 MiB |
| `800x600` | `GMClient` streaming | 131 | 474 | 848 | 8.2 / 10.0 ms | 178 MiB |
| `800x600` | `GMFfm` | 197 | 725 | **1,254** | 5.2 / 6.4 ms | **105 MiB** |
| `800x600` | `vips-ffm` | **375** | **1,211** | 973 | **2.9** / **5.8 ms** | 186 MiB |
| `4000x3000` | `GMClient` batch | 34 | 133 | 244 | 29.7 / 33.1 ms | 147 MiB |
| `4000x3000` | `GMClient` streaming | 30 | 113 | 197 | 37.7 / 47.0 ms | 179 MiB |
| `4000x3000` | `GMFfm` | 36 | 133 | 250 | 28.7 / 32.1 ms | **133 MiB** |
| `4000x3000` | `vips-ffm` | **41** | **157** | **293** | **25.0** / **27.3 ms** | 204 MiB |

What the results show:

- **libvips is faster when the engine processes many pixels.** It is 2.7 times faster for 3 sizes from one decode, and 2.9 times faster for a resize with a full decode. It uses 8-bit pixels and SIMD, and this GraphicsMagick build uses 16-bit pixels.
- **For a thumbnail of a large JPEG, the difference is 15%.** libjpeg-turbo does most of the work, and the two engines use the same library.
- **libvips is slower with 8 threads than with 4 threads on small images.** It has global locks for the setup of each operation, and the setup is a large part of a small image. More threads per operation make it worse: 713 images per second with 8.

## Credits & License

Originally created by Kenneth Xu as [sharneng/gm4java](https://github.com/sharneng/gm4java).

Licensed under the [Apache License, Version 2.0](LICENSE). See [NOTICE](NOTICE) for the attribution.

To report a vulnerability, see [SECURITY.md](SECURITY.md). To contribute, see [CONTRIBUTING.md](CONTRIBUTING.md). The changes of each version are in [CHANGELOG.md](CHANGELOG.md).
