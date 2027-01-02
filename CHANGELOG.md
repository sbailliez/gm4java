# Changelog

## 2.0.0

The first version of gmagick4j, derived from gm4java 1.1.1. The code is the same as in 2.0.0-rc1.

### Changed

- The Maven group is `dev.sokwelabs`, the artifacts start with `gmagick4j`, and the packages start with
  `dev.sokwelabs.gmagick4j`. The README gives the steps to upgrade from gm4java 1.x.
- Java 25 is the minimum version.
- Commons Pool 2 replaces Commons Pool 1.6. JMX is off by default.
- `im4java` is an optional dependency.
- `gmagick4j-client` and `gmagick4j-ffm` are Java modules. `dev.sokwelabs.gmagick4j.ffm.raw` is not exported.
- A file that GraphicsMagick cannot open gives an `IOException`. In gm4java 1.1.1 it gives a `GMException` with
  GraphicsMagick 1.3.42 and 1.3.50.
- A raw command that hides `set` behind quotes, such as `s"e"t -feedback off`, is refused.

### Added

- `gmagick4j-client`: a client with batch and streaming modes. Its only dependency is `org.jspecify:jspecify`, which
  contains annotations and no code that runs.
- `gmagick4j-ffm`: in-process bindings to GraphicsMagick 1.3.47 or later.
- `GMCommand`, a command builder that replaces `im4java`.
- Command timeouts, output limits, GraphicsMagick resource limits, and pool statistics.
- `GMSession.identify(byte[])`, which reads only the header of a JPEG, PNG, HEIC, or AVIF. It does not find damaged
  pixel data.
- `GMSession.readBytesForResize`, which decodes a JPEG at a reduced size when the output is small.
- `ImageSniffer`, which finds the format of an image from its first bytes before GraphicsMagick reads it.
- HEIC and AVIF input from files, bytes, and streams.
