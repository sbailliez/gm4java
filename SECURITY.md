# Security Policy

## Report a vulnerability

Do not open a public issue. Use the
[private report form](https://github.com/sokwelabs/gmagick4j/security/advisories/new) on GitHub.

Give the version of gmagick4j, the output of `gm version`, and the steps or the image that show the problem.

## Supported versions

Only the newest version gets security repairs.

## Scope

gmagick4j starts or calls GraphicsMagick, which decodes the images. Report a defect in a decoder to the
[GraphicsMagick project](http://www.graphicsmagick.org/). Report it here if gmagick4j lets an input get past
`ImageSniffer`, a resource limit, a timeout, or the validation of the command.

For images from an untrusted source, use `gmagick4j-client`, which decodes in a separate process, and set the
resource limits. `gmagick4j-ffm` decodes in the JVM process, so a crash in a decoder stops the JVM.
