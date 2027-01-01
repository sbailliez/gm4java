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

## Release

1. Set the version in all the POM files: `./mvnw versions:set -DnewVersion=2.0.0 -DgenerateBackupPoms=false`. Update the
   changelog and push the commit to `master`.
2. Push a tag with the same version: `git tag v2.0.0 && git push origin v2.0.0`. The `Release` workflow runs the tests,
   signs the artifacts, and uploads them to Maven Central.
3. Examine the files on [central.sonatype.com](https://central.sonatype.com/publishing/deployments) and click "Publish".
   You cannot change or remove a published version.
4. Set the next `-SNAPSHOT` version.

To make the signed bundle without an upload, set `MAVEN_GPG_KEY` and `MAVEN_GPG_PASSPHRASE`, and run
`./mvnw deploy -Prelease -DskipTests -DskipUpload=true` on a version that is not a `-SNAPSHOT`.
