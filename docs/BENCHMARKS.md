# Benchmarks

The `gmagick4j-benchmarks` module compares `GMClient` (batch and streaming), `GMFfm`, and `vips-ffm` 1.11.2, which calls libvips. It has 4 workloads: read the metadata, make one thumbnail, make 3 sizes, and make thumbnails from many threads.

**Use these results as a guide, not as a verdict.** They are from one computer, one synthetic image, and one version of each library. Read the [gotchas](#gotchas), and then [measure your own images on your own server](#make-your-own-measurement).

## Run the suite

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

### Comparison with libvips

Use the `Dockerfile`. It builds GraphicsMagick 1.3.50 and libvips 8.19.0 with the same libjpeg-turbo:

```bash
./mvnw -pl gmagick4j-benchmarks -am package -DskipTests
docker build -t gmagick4j-benchmarks -f gmagick4j-benchmarks/Dockerfile .
docker run --rm -v "$PWD/gmagick4j-benchmarks/target:/work:ro" -w /work gmagick4j-benchmarks \
  java --enable-native-access=ALL-UNNAMED -cp "classes:lib/*" \
  dev.sokwelabs.gmagick4j.benchmarks.BenchmarkRunner --quick-vips
```

On Linux, the runner also measures the CPU time and the memory (`ProcessTreeProfiler`).

## Gotchas

Some of these change the result more than the choice of the engine. The suite controls all of them.

### Both engines

| Gotcha | What happens | What the suite does |
|---|---|---|
| **The JPEG library** | The JPEG decoder does most of the work for a thumbnail of a large JPEG. Homebrew links libvips to `mozjpeg` and GraphicsMagick to `jpeg-turbo`, so on macOS you also compare 2 JPEG libraries. | The `Dockerfile` uses one libjpeg-turbo, and its build fails if the libraries are different. |
| **Reduction in the decoder** | libjpeg can decode a JPEG at 1/2, 1/4, or 1/8 of its size. Without this, GraphicsMagick needs 102 ms instead of 28 ms for a 4000x3000 JPEG. | Both engines decode to 1000x750 before they resize to 300x225. |
| **Huffman tables** | GraphicsMagick optimizes the Huffman tables of a JPEG by default. libvips does not (`optimize-coding`). The optimized file is smaller, but it takes more time. | Both engines optimize them. |
| **Rotation** | `thumbnail` of libvips applies the EXIF orientation. GraphicsMagick does not, unless you ask for it. | Both engines do not rotate. |
| **Chroma subsampling, quality, metadata** | The defaults can be different, and they change the size of the file and the time. | Both engines write 4:2:0, `Q=85`, and no metadata. |
| **The output** | A fast result can be a different image. | The files differ by 2 bytes or less, and the images agree with a PSNR of 45 dB or more. |

### GraphicsMagick

| Gotcha | What happens | What the suite does |
|---|---|---|
| **OpenMP** | On Linux, GraphicsMagick usually has OpenMP and uses all the CPUs for one image. One image is faster, but it uses more CPU time. The GraphicsMagick of Homebrew has no OpenMP. | One thread for each operation. |
| **OpenMP keeps its limit for each thread** | `SetMagickResourceLimit(ThreadsResource, 1)` changes only the thread that calls it. Other threads continue to use all the CPUs. | `GMFfm` sets the limit in each thread that uses a wand. |
| **Size hint** | GraphicsMagick reduces a JPEG in the decoder only if you give a size (`-size`). `GMClient` adds it when the operations permit it. `GMFfm` has `readBytesForResize`. | The results show both cases. |
| **Quantum depth** | A Q16 build uses 16 bits for each channel, and libvips uses 8 bits for a JPEG. A Q8 build processes less data. | Q16, as in the Homebrew package. |
| **Child processes** | `GMClient` does its work in `gm` processes. A JVM profiler shows almost no CPU time and no memory for them. | `ProcessTreeProfiler` measures the JVM and its child processes. |

### libvips

| Gotcha | What happens | What the suite does |
|---|---|---|
| **`VIPS_CONCURRENCY` and `vips_concurrency_set`** | The number of worker threads for one operation. The default is the number of CPUs, or the number of performance cores on Apple Silicon. On a server that processes many images at the same time, the default can make libvips slower. See [the number of CPUs](#5-the-number-of-cpus). | `vips_concurrency_set(1)`. |
| **Global locks** | libvips uses locks of the process when it builds and frees an operation. For small images on 8 or more CPUs, the threads wait for these locks. | Results for a small and a large image. |
| **Operation cache** | libvips keeps the results of the last operations. A benchmark that uses the same image again can measure the cache. | `vips_cache_set_max(0)`. |
| **SIMD** | libvips needs `libhwy` (or `orc`) at build time for its fast resize code. Make sure that `vips --vips-config` shows it. | The `Dockerfile` installs `libhwy`. |

### Memory

- Set the Java heap to a fixed size. Otherwise, the growth of the heap hides the native memory.
- Use PSS, not RSS, for more than one process. RSS counts the shared libraries one time for each process.
- glibc keeps memory that the program freed. Another allocator, such as jemalloc, gives other values.

## Results

JDK 25, Ubuntu 26.04 in Docker on an Apple M5 Pro (18 CPUs), 2 forks of 3 iterations. CPU and memory include the `gm` processes. Memory is the peak (PSS) above an idle JVM.

### 1. `identify` (time for one image, lower is better)

| Input | Size | `GMClient` | `GMFfm` | `vips-ffm` |
|---|---|---:|---:|---:|
| `Path` | `800x600` | 0.04 ms | **0.01 ms** | 0.04 ms |
| `Path` | `4000x3000` | 0.04 ms | **0.01 ms** | 0.04 ms |
| `byte[]` | `800x600` | 1.52 ms | **0.01 ms** | 0.02 ms |
| `byte[]` | `4000x3000` | 1.53 ms | **0.07 ms** | 0.08 ms |

### 2. `byte[]` to a 300x225 `byte[]` (time for one image, lower is better)

| Path | `800x600` | `4000x3000` |
|---|---:|---:|
| `GMClient` batch + temp files | 5.25 ms | 30.4 ms |
| `GMClient` streaming | 7.56 ms | 33.4 ms |
| `GMFfm` `readBytesForResize` | 5.16 ms | 28.3 ms |
| `vips-ffm` `thumbnailBuffer` | **2.64 ms** | **24.0 ms** |
| `GMFfm` full decode | 5.16 ms | 102.1 ms |
| `vips-ffm` full decode | **2.57 ms** | **35.7 ms** |

### 3. `4000x3000` to 1600, 800, and 300 pixels (time for the 3 images, lower is better)

| Strategy | `GMClient` | `GMFfm` | `vips-ffm` |
|---|---:|---:|---:|
| One decode | 156.0 ms | 156.8 ms | **57.5 ms** |
| One decode for each size | 213.1 ms | 216.6 ms | **101.3 ms** |
| Memory, one decode | 184 MiB | 181 MiB | **103 MiB** |

### 4. Many threads, each makes 300x225 images (images per second, higher is better)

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

### 5. The number of CPUs

8 threads make 300x225 images, and the container has 2, 4, 8, or 18 CPUs. The values are images per second, and higher is better. "Default" is one libvips worker for each CPU.

| Source | Implementation | 2 CPUs | 4 CPUs | 8 CPUs | 18 CPUs |
|---|---|---:|---:|---:|---:|
| `800x600` | `GMFfm` | 371 | 729 | **1,290** | **1,302** |
| `800x600` | `vips-ffm`, concurrency 1 | **668** | **1,104** | 963 | 973 |
| `800x600` | `vips-ffm`, default | 656 | 1,016 | 814 | 473 (1 fork) |
| `4000x3000` | `GMFfm` | 68 | 135 | 253 | 254 |
| `4000x3000` | `vips-ffm`, concurrency 1 | **79** | **155** | **275** | **293** |
| `4000x3000` | `vips-ffm`, default | 79 | 156 | 264 | 259 (1 fork) |

## What the results show

- **libvips is faster when the engine processes many pixels.** It is 2.7 times faster for 3 sizes from one decode, and 2.9 times faster for a resize with a full decode. It uses 8-bit pixels and SIMD, and this GraphicsMagick build uses 16-bit pixels.
- **For a thumbnail of a large JPEG, the difference is 15%.** libjpeg-turbo does most of the work, and the two engines use the same library.
- **For small images on many threads, the number of CPUs decides.** On 2 and 4 CPUs, libvips is 1.5 to 1.8 times faster than `GMFfm`. On 8 CPUs or more, `GMFfm` is 1.3 times faster, because the global locks of libvips stop it at approximately 1,000 to 1,200 images per second.
- **A libvips concurrency of 1 is a good start for a server.** With 2 and 4 CPUs, the default gives almost the same result. With more CPUs, it is slower and uses more memory. For one large image at a time, more workers help a little: the 3 sizes take 52.7 ms with 8 workers and 57.5 ms with 1.

## Make your own measurement

These results are not perfect. Keep the settings above in mind, know that there can be more of them, and make your own benchmark:

1. Use your own images. The size, the noise, the format, and the metadata change the result.
2. Use the computer, the container limits, and the library packages of your production.
3. Use your own number of threads at the same time, and try more than one value for the threads of each operation.
4. Compare the output images before you compare the times.
5. Measure the CPU time and the memory also. An engine that is faster for one image can process fewer images per second on a busy server.

To change the number of threads for each operation, add `-Dbenchmark.threadsPerOperation=4` to the `java` command. To limit the CPUs, add `--cpuset-cpus 0-3` to the `docker run` command.
