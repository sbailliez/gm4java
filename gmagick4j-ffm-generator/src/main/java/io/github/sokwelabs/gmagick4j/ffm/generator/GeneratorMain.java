/*
 * Copyright (c) 2011 Original Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.sokwelabs.gmagick4j.ffm.generator;

import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.ParsedHeaderApi;
import io.github.sokwelabs.gmagick4j.ffm.generator.CodeGenerator.GenerationReport;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * CLI entry point for regenerating {@code gmagick4j-ffm} Java sources from GraphicsMagick C headers.
 */
public final class GeneratorMain {
    private static final String DEFAULT_MANIFEST_RESOURCE = "/wand-api-manifest.json";

    private GeneratorMain() {
    }

    /**
     * Runs the generator. Supported options:
     * <ul>
     * <li>{@code --include-dir <dir>} GraphicsMagick include directory containing {@code wand/wand_api.h}</li>
     * <li>{@code --ast-json <file>} optional pre-dumped Clang AST JSON file (skips invoking {@code clang})</li>
     * <li>{@code --manifest <file>} optional override manifest JSON file</li>
     * <li>{@code --output <dir>} target Java source directory</li>
     * </ul>
     *
     * @param args
     *            command-line arguments
     * @throws IOException
     *             if reading headers/manifest or writing sources fails
     * @throws InterruptedException
     *             if waiting for {@code clang} is interrupted
     */
    public static void main(String[] args) throws IOException, InterruptedException {
        Path includeDir = Path.of("/opt/homebrew/include/GraphicsMagick");
        Path astJsonFile = null;
        Path manifestFile = null;
        Path outputDir = Path.of("gmagick4j-ffm/src/main/java");

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--include-dir" -> includeDir = Path.of(requireArg(args, ++i, "--include-dir"));
                case "--ast-json" -> astJsonFile = Path.of(requireArg(args, ++i, "--ast-json"));
                case "--manifest" -> manifestFile = Path.of(requireArg(args, ++i, "--manifest"));
                case "--output" -> outputDir = Path.of(requireArg(args, ++i, "--output"));
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        String astJson = astJsonFile != null ? Files.readString(astJsonFile, StandardCharsets.UTF_8) : dumpAst(includeDir);
        String manifestJson = loadManifest(manifestFile);

        ParsedHeaderApi api = ClangAstParser.parse(astJson);
        WandApiManifest manifest = WandApiManifest.parse(manifestJson);
        GenerationReport report = CodeGenerator.generate(api, manifest, outputDir);

        System.out.printf(
                "Generated gmagick4j-ffm: %d files, %d enums, %d raw functions, %d wrapped methods (%d excluded)%n",
                report.filesWritten(), report.enumCount(), report.rawFunctionCount(),
                report.wrappedMethodCount(), report.excludedCount());
    }

    private static String dumpAst(Path includeDir) throws IOException, InterruptedException {
        Path wandApi = includeDir.resolve("wand/wand_api.h");
        if (!Files.isRegularFile(wandApi)) {
            throw new IllegalArgumentException("Header not found: " + wandApi);
        }
        List<String> cmd = List.of(
                "clang", "-D_MAGICK_SYMBOLS_H", "-D_MAGICK_WAND_SYMBOLS_H",
                "-Xclang", "-ast-dump=json", "-fsyntax-only",
                "-I" + includeDir.toAbsolutePath(), wandApi.toAbsolutePath().toString());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        Process process = pb.start();
        byte[] stdout = process.getInputStream().readAllBytes();
        int exit = process.waitFor();
        if (exit != 0) {
            throw new IllegalStateException("clang exited with code " + exit);
        }
        return new String(stdout, StandardCharsets.UTF_8);
    }

    private static String loadManifest(@Nullable Path manifestFile) throws IOException {
        if (manifestFile != null) {
            return Files.readString(manifestFile, StandardCharsets.UTF_8);
        }
        try (InputStream in = GeneratorMain.class.getResourceAsStream(DEFAULT_MANIFEST_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing bundled resource " + DEFAULT_MANIFEST_RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String requireArg(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }
}
