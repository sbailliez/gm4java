# AGENTS.md

Instructions, architecture boundaries, quality gates, and lessons learned for working in `gmagick4j`.

## Project Overview & Module Boundaries

Java 25 multi-module Maven reactor (`dev.sokwelabs:gmagick4j-parent:2.0.0-SNAPSHOT`):

| Module | Artifact / Role | Dependency Rules |
|---|---|---|
| `gmagick4j-client` | Modern standalone Java 25 client (`dev.sokwelabs.gmagick4j.client`) | **Zero third-party runtime deps** — only compile-time `org.jspecify:jspecify` and JDK `System.Logger`. Never pull in `commons-pool2`, `slf4j-api`, or `im4java`. |
| `gmagick4j` | gm4java 1.x API under new package names (`dev.sokwelabs.gmagick4j.engine.*`, `dev.sokwelabs.gmagick4j.engine.support.*`, optional `provided` `dev.sokwelabs.gmagick4j.im4java.*`) | Preserve the gm4java 1.x classes and methods, Apache Commons Pool 2, and `provided` `im4java`. |
| `gmagick4j-ffm` | In-process Java 25 FFM bindings to `libGraphicsMagickWand` (`dev.sokwelabs.gmagick4j.ffm`) | Depends only on `gmagick4j-client` + JDK 25 FFM. |
| `gmagick4j-ffm-generator` | Build-time Clang JSON AST code generator for `gmagick4j-ffm` | **Zero third-party runtime deps**. |
| `gmagick4j-benchmarks` | Leaf JMH benchmark suite comparing `GMClient`, `GMFfm`, and optional `vips-ffm` | Nothing may depend on this module. Keep optional third-party engines isolated in separate benchmark classes so GM-only runs and CI never need `libvips`. |

## Build, Verification & Benchmark Commands

```bash
# Full build, Error Prone/NullAway, tests (incl. native FFM tests), JaCoCo, Javadoc, Checkstyle
./mvnw -B verify -Dgmagick4j.ffm.requireNative=true

# Offline equivalent (when dependencies are already cached)
./mvnw -o -B verify -Dgmagick4j.ffm.requireNative=true

# Full verification including soak and leak test suites
./mvnw -B verify -Psoak -Dgmagick4j.ffm.requireNative=true

# Mutation tests of ImageSniffer and the command checks (the report is in target/pit-reports)
./mvnw -B verify -Pmutation -pl gmagick4j-client,gmagick4j

# Regenerate FFM bindings after editing the generator or wand-api-manifest.json
./gmagick4j-ffm-generator/regenerate.sh           # local clang + GraphicsMagick headers
./gmagick4j-ffm-generator/regenerate.sh --docker  # pinned container build

# Build and run JMH benchmarks
./mvnw -pl gmagick4j-benchmarks -am package -DskipTests
java --enable-native-access=ALL-UNNAMED \
  -cp "gmagick4j-benchmarks/target/classes:$(cat gmagick4j-benchmarks/target/runtime.classpath)" \
  dev.sokwelabs.gmagick4j.benchmarks.BenchmarkRunner --quick
```

Supported `BenchmarkRunner` modes: `--quick` (GM-only, no `libvips` required), `--quick-vips` (or `--quick --with-vips`), `--vips-only`, or standard JMH CLI arguments (e.g. `IdentifyBenchmark -f 1 -wi 2 -i 3`).

Note on native access: running `gmagick4j-ffm` requires `--enable-native-access=dev.sokwelabs.gmagick4j.ffm` (or `--enable-native-access=ALL-UNNAMED` on the classpath).

## Quality Gates

Every change must satisfy all reactor gates:

- **Java 25** (`maven.compiler.release=25`) with `-Xlint:all,-serial` and `-Werror`, so a javac or Error Prone warning in main code fails the build. `gmagick4j-ffm` also turns off `restricted`. `gmagick4j-benchmarks` has no Error Prone and no `-Werror`.
- **Null safety**: JSpecify `@NullMarked` on every package (`package-info.java`), enforced via Error Prone + NullAway at `ERROR` (`AnnotatedPackages=dev.sokwelabs.gmagick4j`, `JSpecifyMode=true`).
- **Checkstyle** (`checkstyle-config.xml`): **0 violations** — max line length `128`, UTF-8, LF ending with final newline, no trailing whitespace, no tabs, no star/unused/redundant imports, no magic numbers, Javadoc on packages/types/public-protected fields, `FinalClass`, `HideUtilityClassConstructor`, `MissingSwitchDefault`, no `TODO` comments.
- **Javadoc**: `doclint=all,-missing` must pass during `package`.
- **Coverage (JaCoCo)**: `>= 90%` line and `>= 80%` branch per bundle. `gmagick4j-ffm` has 90% and 72% without the generated `*Raw` classes, `gmagick4j-ffm-generator` has 85% and 70%, and `gmagick4j-benchmarks` skips the check.
- **Mutation tests (PIT)**: `>= 90%` of the mutants of `ImageSniffer` and both `BatchCommand` classes. The weekly `soak.yml` workflow runs them.
- **CI** runs the build on Ubuntu with GraphicsMagick 1.3.47 (the oldest version that `gmagick4j-ffm` accepts) and 1.3.50, and on macOS with the Homebrew version.
- **Modules**: `gmagick4j-client` and `gmagick4j-ffm` have a `module-info.java`. Tests run on the class path, and `ModuleDescriptorTest` loads the classes as modules. Export each new public package.

## DOs & DON'Ts — Lessons Learned

### GraphicsMagick Batch & CLI (`gmagick4j`, `gmagick4j-client`)

- **DO** use per-process random `-pass`/`-fail` sentinels in `gm batch` so command output containing `OK`/`NG` can never desynchronize pooled workers.
- **DON'T** put `%r`, `%k`, `%q`, or `%A` in `identify -ping -format`. In GraphicsMagick, requesting any of those four specifiers silently disables `-ping` and triggers a full pixel cache allocation and decode (300–400× slower on 12 MP images). Keep default probes limited to ping-safe specifiers (`%w`, `%h`, `%m`, `%n`, `%[EXIF:Orientation]`).
- **DO** validate the 4096-byte UTF-8 `gm batch` buffer limit and reject unbalanced quotes, control characters, blank/comment lines, and `set` built-ins before sending commands.
- **DO** remove the quotes from the first word before the check for `set`. GraphicsMagick reads `s"e"t` as `set`, and `set -feedback off` blocks the connection.
- **DO** call `Process.waitFor` with a timeout before you read a short output. A read to the end of the stream waits forever for a process that hangs.
- **DO** run `ImageSniffer` magic-byte checks before invoking GraphicsMagick (including the ISOBMFF box-size header check against EPT/FIG polyglots, and the compatible brands after `mif1`/`msf1`, which tell AVIF from HEIF), pin input decoders with `<prefix>:/abs/path`, and default single-frame operations to `[0]`.
- **DO** name the limit variables `MAGICK_LIMIT_<RESOURCE>`. `MAGICK_<RESOURCE>_LIMIT` is ImageMagick syntax, and GraphicsMagick ignores it without an error. Prove a limit with a real `gm`, not only with the environment map.
- **DO** put `-orient TopLeft` directly after a HEIF or AVIF input. The decoder applies the container rotation, but the EXIF orientation stays, so `-auto-orient` or a viewer turns the image again.
- **DON'T** send HEIF or AVIF through stdin: GraphicsMagick 1.3.50 fails with `Memory allocation failed (-)`. Use a temporary file.
- **DO** default `OMP_NUM_THREADS=1` to avoid OpenMP thread oversubscription under concurrent callers.
- **DO** locate the `gm` executable by inspecting `PATH` and standard install directories directly — **DON'T** spawn `ProcessBuilder(path).start()` probes that leak un-reaped processes or open streams.

### Java 25 FFM & Native Interop (`gmagick4j-ffm`, `gmagick4j-ffm-generator`)

- **DO** bind only opaque Wand handles (`MagickWand`, `PixelWand`, `DrawingWand`) plus the MagickCore functions in `ClangAstParser.CORE_ALLOWLIST` (lifecycle, resources, and `PingBlob`). **DON'T** bind internal MagickCore structs (`Image`, `ImageInfo`, etc.) whose layouts vary across Q8/Q16/Q32 builds.
- **DO** initialize GraphicsMagick once with `InitializeMagickEx(NULL, MAGICK_OPT_NO_SIGNAL_HANDER, NULL)` (preserves HotSpot signal handlers) and default `ThreadsResource=1`.
- **DO** set limits through `ResourceLimiter`. OpenMP keeps the number of threads for each OS thread, so `MagickWand.handle()` applies `ThreadsResource` again before each native call.
- **DO** create new wands by cloning a single empty template wand per type under lock rather than calling `New*Wand()` concurrently (avoids MT-unsafe `setlocale(3)`).
- **DO** bind all wands to the session's `Arena.ofConfined()`, keep `GMSession.close()` owner-thread-safe, and use short-lived scratch arenas for temporary C strings and out-parameters.
- **DO** preserve distinct ABI layout kinds for `C_LONG`, `C_ULONG`, `C_SIZE_T`, `C_SSIZE_T`, `INT64`, and `UINT64` (LLP64 safety) and guard unsigned arguments as non-negative.
- **DO** guard known C abort traps before crossing into native code (e.g., empty-wand `MagickWriteImages` triggers `SIGABRT`).
- **DO** compare `MagickLibVersion` (the number from `GetMagickVersion`), not the version text, in `NativeBindings`. Debian ships a `1.4 snapshot` that is older than 1.3.47. Raise `MIN_VERSION` and `MIN_LIB_VERSION` when regenerated bindings use a newer function.
- **DO** change the GraphicsMagick version of CI in `.github/actions/graphicsmagick/build.sh` (SHA-256 of each version), the default in `action.yml`, and the matrix in `ci.yml`. If `MIN_VERSION` changes, change the oldest version of the matrix also.
- **DO** keep support for `--enable-symbol-prefix` (`Gm*`-prefixed symbols) and macOS/Linux/Windows library search paths in `NativeBindings`.
- **DON'T** hand-edit generated files under `dev.sokwelabs.gmagick4j.ffm.raw`, `dev.sokwelabs.gmagick4j.ffm.enums`, or `*WandBase`. Modify `gmagick4j-ffm-generator` or `wand-api-manifest.json` and run `regenerate.sh`.
- **DO** note the Wand API gap: `wand/magick_wand.h` has `MagickPingImage` for file paths, not `MagickPingImageBlob` for `byte[]`. `BlobPing` calls the MagickCore function `PingBlob` and reads the result with `TranslateText`, so `Image` and `ImageInfo` stay opaque pointers. Do not read or write their fields through struct offsets.
- **DO** pin the decoder of a blob with a file name of `<prefix>:` (`MagickSetFilename`) and erase the name after the read. `MagickSetFormat` does not pin it: the content overrides the format. `PingBlob` has no file name parameter, so `BlobPing` first makes sure that `GetMagickFileFormat` finds the format of `ImageSniffer`.
- **DON'T** give a JPEG size hint that is larger than the image. The decoder then enlarges the image. The hint must also not change the result: when you add an operation to `GMRecipe` or `GMPipeline`, add it to the safe lists of `ShrinkHint` only if it does not use the size or the positions of the pixels.

### JVM Memory & I/O Hygiene

- **DON'T** use `Files.readAllBytes(Path)` (or unchunked `FileChannel` bulk reads/writes) for image files in production code. In JDK 25, `Files.readAllBytes` issues a single unchunked `ChannelInputStream.read(buf, 0, size)` that caches an image-sized direct `ByteBuffer` in `sun.nio.ch.Util.bufferCache` per thread for the thread's lifetime.
- **DO** use `new FileInputStream(file).readAllBytes()` for bulk image reads (bypasses `FileChannel` and the direct buffer cache). Note that JDK 25's `Files.write(Path, byte[])` loops in 8 KiB chunks and is safe, whereas Commons IO `FileUtils.writeByteArrayToFile` / `readFileToByteArray` are not.
- **DON'T** override `finalize()`. Always prefer try-with-resources, using `java.lang.ref.Cleaner` only as a safety net for unclosed handles.

### Benchmarking (`gmagick4j-benchmarks`)

- **DO** keep the results and the gotchas in `docs/BENCHMARKS.md`. The README has only a summary.
- **DO** keep optional third-party libraries (e.g., `vips-ffm`) in separate `Vips*Benchmark` classes so forked JMH VMs never cross-contaminate native libraries and GM-only runs never require `libvips`.
- **DO** keep the two engines equal: the same JPEG fixtures, the same decoded size, output `Q=85` with optimized Huffman tables (`optimize-coding`) and no metadata, `Lanczos` / `Lanczos3`, one thread per operation (`-Dbenchmark.threadsPerOperation=1`), and no libvips operation cache. After a change, compare the output files.
- **DO** run the `vips-ffm` comparison in `gmagick4j-benchmarks/Dockerfile`. Homebrew links libvips to `mozjpeg` and GraphicsMagick to `jpeg-turbo`.
- **DO** use `ProcessTreeProfiler` (Linux) for CPU time and memory. A JVM profiler does not see the `gm` processes of `GMClient`.
- **DON'T** enable `maven-shade-plugin` unless required; `gmagick4j-benchmarks` uses `maven-dependency-plugin:build-classpath` (`target/runtime.classpath`) so offline builds work cleanly.
- **DO** remember that JMH forked VMs communicate over loopback TCP sockets, so sandboxed environments without loopback access must allow networking when running JMH forks.

### Git & Privacy Hygiene

- **DO** commit using a GitHub no-reply author email (e.g., `<id>+<username>@users.noreply.github.com`) rather than a personal or work email address.
- **DON'T** include personal/work email addresses or unrelated organization, service, or internal repository references in code, docs, tests, or commit messages.
