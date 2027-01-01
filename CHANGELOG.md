# Changelog

## 2.0.0-rc1

Release candidate of the first version of gmagick4j, derived from gm4java 1.1.1.

### Changed

- The Maven group is `dev.sokwelabs`, the artifacts start with `gmagick4j`, and the packages start with
  `dev.sokwelabs.gmagick4j`. The README gives the steps to upgrade from gm4java 1.x.
- Java 25 is the minimum version.
- Commons Pool 2 replaces Commons Pool 1.6. JMX is off by default.
- `im4java` is an optional dependency.
- `gmagick4j-client` and `gmagick4j-ffm` are Java modules. `dev.sokwelabs.gmagick4j.ffm.raw` is not exported.
- A raw command that hides `set` behind quotes, such as `s"e"t -feedback off`, is refused.

### Added

- `gmagick4j-client`: a client with no runtime dependencies, with batch and streaming modes.
- `gmagick4j-ffm`: in-process bindings to GraphicsMagick 1.3.47 or later.
- `GMCommand`, a command builder that replaces `im4java`.
- Command timeouts, output limits, GraphicsMagick resource limits, and pool statistics.
- `GMSession.identify(byte[])`, which reads only the header of a JPEG, PNG, HEIC, or AVIF. It does not find damaged
  pixel data.
- `GMSession.readBytesForResize`, which decodes a JPEG at a reduced size when the output is small.
- `ImageSniffer`, which finds the format of an image from its first bytes before GraphicsMagick reads it.
- HEIC and AVIF input from files, bytes, and streams.
