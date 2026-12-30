# Contributing

You need Java 25 and GraphicsMagick. `gmagick4j-ffm` needs GraphicsMagick 1.3.47 or later. The Maven wrapper
downloads Maven.

1. Make your change, with a test that fails without it.
2. Run the full build:

   ```bash
   ./mvnw -B verify -Dgmagick4j.ffm.requireNative=true
   ```

3. Add a line to `CHANGELOG.md` if the change affects users.
4. Open a pull request.

[AGENTS.md](AGENTS.md) gives the module boundaries, the quality gates, and the known traps of GraphicsMagick. Do not
edit the generated files of `gmagick4j-ffm` by hand. Change the generator and run
`./gmagick4j-ffm-generator/regenerate.sh`.

Your contribution is licensed under the [Apache License, Version 2.0](LICENSE).
