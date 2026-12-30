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

import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.CTypeKind;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.ParsedHeaderApi;
import io.github.sokwelabs.gmagick4j.ffm.generator.CodeGenerator.GenerationReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClangAstParserAndCodeGeneratorTest {
    private static final String SYNTHETIC_AST = """
            {
              "kind": "TranslationUnitDecl",
              "inner": [
                {
                  "id": "e1",
                  "kind": "EnumDecl",
                  "loc": {"file": "/usr/include/GraphicsMagick/magick/image.h"},
                  "inner": [
                    {"kind": "EnumConstantDecl", "name": "UndefinedFilter"},
                    {
                      "kind": "EnumConstantDecl",
                      "name": "LanczosFilter",
                      "inner": [{"kind": "ConstantExpr", "value": "13"}]
                    },
                    {"kind": "EnumConstantDecl", "name": "BesselFilter"},
                    {"kind": "EnumConstantDecl", "name": "HighBitFilter",
                     "inner": [{"kind": "ConstantExpr", "value": "2147483648"}]}
                  ]
                },
                {
                  "kind": "TypedefDecl",
                  "name": "FilterTypes",
                  "inner": [{"kind": "ElaboratedType", "ownedTagDecl": {"id": "e1", "kind": "EnumDecl"}}]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "InitializeMagickEx",
                  "loc": {"file": "/usr/include/GraphicsMagick/magick/magick.h"},
                  "type": {"qualType": "unsigned int (const char *, unsigned int, ExceptionInfo *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "path", "type": {"qualType": "const char *"}},
                    {"kind": "ParmVarDecl", "name": "options", "type": {"qualType": "unsigned int"}},
                    {"kind": "ParmVarDecl", "name": "exception", "type": {"qualType": "ExceptionInfo *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "SetMagickResourceLimit",
                  "loc": {"includedFrom": {"file": "/usr/include/GraphicsMagick/wand/wand_api.h"}},
                  "type": {"qualType": "unsigned int (const FilterTypes, const magick_int64_t)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "type", "type": {"qualType": "const FilterTypes"}},
                    {"kind": "ParmVarDecl", "name": "limit", "type": {"qualType": "const magick_int64_t"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "ShouldIgnoreNonWandAfterIncludedFrom",
                  "loc": {"includedFrom": {"file": "/usr/include/GraphicsMagick/wand/wand_api.h"}},
                  "type": {"qualType": "void (void)"}
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickResizeImage",
                  "loc": {"file": "C:\\\\gm\\\\include\\\\wand\\\\magick_wand.h"},
                  "type": {"qualType": "unsigned int (MagickWand *, const unsigned long, const size_t, const FilterTypes, const double)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "", "type": {"qualType": "MagickWand *"}},
                    {"kind": "ParmVarDecl", "name": "class", "type": {"qualType": "const unsigned long"}},
                    {"kind": "ParmVarDecl", "name": "rows", "type": {"qualType": "const size_t"}},
                    {"kind": "ParmVarDecl", "name": "filter", "type": {"qualType": "const FilterTypes"}},
                    {"kind": "ParmVarDecl", "name": "blur", "type": {"qualType": "const double"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickGetImageFormat",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "char *(MagickWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickGetImageGeometry",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "const char *(MagickWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickGetVersion",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "const char *(unsigned long *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "version", "type": {"qualType": "unsigned long *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickGetImageFilter",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "FilterTypes (MagickWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickResetIterator",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "void (MagickWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickHasNextImage",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "unsigned int (MagickWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickGetImageWidth",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "unsigned long (MagickWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickBadRawPtr",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "void (MagickWand *, double *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "MagickWand *"}},
                    {"kind": "ParmVarDecl", "name": "out", "type": {"qualType": "double *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "PixelSetColor",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/pixel_wand.h"},
                  "type": {"qualType": "unsigned int (PixelWand *, const char *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "PixelWand *"}},
                    {"kind": "ParmVarDecl", "name": "color", "type": {"qualType": "const char *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickDrawSetFillColor",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/drawing_wand.h"},
                  "type": {"qualType": "void (DrawingWand *, const PixelWand *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "DrawingWand *"}},
                    {"kind": "ParmVarDecl", "name": "fill", "type": {"qualType": "const PixelWand *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickDrawSetStrokeAntialias",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/drawing_wand.h"},
                  "type": {"qualType": "void (DrawingWand *, const unsigned int)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "DrawingWand *"}},
                    {"kind": "ParmVarDecl", "name": "antialias", "type": {"qualType": "const unsigned int"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickDrawAnnotation",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/drawing_wand.h"},
                  "type": {"qualType": "void (DrawingWand *, const double, const double, const unsigned char *)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "DrawingWand *"}},
                    {"kind": "ParmVarDecl", "name": "x", "type": {"qualType": "const double"}},
                    {"kind": "ParmVarDecl", "name": "y", "type": {"qualType": "const double"}},
                    {"kind": "ParmVarDecl", "name": "text", "type": {"qualType": "const unsigned char *"}}
                  ]
                },
                {
                  "kind": "FunctionDecl",
                  "name": "FormatMagickString",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "int (char *, const size_t, const char *, ...)"}
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickReadImageFile",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "unsigned int (MagickWand *, FILE *)"}
                },
                {
                  "kind": "FunctionDecl",
                  "name": "MagickDisplayImage",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "unsigned int (MagickWand *, const char *)"}
                },
                {
                  "kind": "FunctionDecl",
                  "name": "GMPrivateHelper",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/magick_wand.h"},
                  "type": {"qualType": "void (void)"}
                },
                {
                  "kind": "FunctionDecl",
                  "name": "PixelGetRedQuantum",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/pixel_wand.h"},
                  "type": {"qualType": "Quantum (const PixelWand *)"}
                },
                {
                  "kind": "FunctionDecl",
                  "name": "PixelSetRedQuantum",
                  "loc": {"file": "/usr/include/GraphicsMagick/wand/pixel_wand.h"},
                  "type": {"qualType": "void (PixelWand *, const Quantum)"},
                  "inner": [
                    {"kind": "ParmVarDecl", "name": "wand", "type": {"qualType": "PixelWand *"}},
                    {"kind": "ParmVarDecl", "name": "red", "type": {"qualType": "const Quantum"}}
                  ]
                }
              ]
            }
            """;

    private static final String VALID_MANIFEST = """
            {
              "enums": [{"cName": "FilterTypes", "javaName": "FilterType"}],
              "magickWand": [
                {"cName": "MagickResizeImage", "javaName": "resize", "kind": "PASS_FAIL",
                 "params": ["columns", "rows", "filter", "blur"], "doc": "Resizes."},
                {"cName": "MagickGetImageFormat", "javaName": "format", "kind": "OWNED_STRING",
                 "params": [], "doc": "Gets format."},
                {"cName": "MagickGetImageGeometry", "javaName": "geometry", "kind": "CONST_STRING",
                 "params": [], "doc": "Gets geometry."},
                {"cName": "MagickGetImageFilter", "javaName": "filter", "kind": "ENUM_GETTER",
                 "params": [], "doc": "Gets filter."},
                {"cName": "MagickResetIterator", "javaName": "reset", "kind": "VOID_MUTATOR",
                 "params": [], "doc": "Resets."},
                {"cName": "MagickHasNextImage", "javaName": "hasNext", "kind": "BOOL_GETTER",
                 "params": [], "doc": "Checks next."},
                {"cName": "MagickGetImageWidth", "javaName": "width", "kind": "PRIMITIVE_GETTER",
                 "params": [], "doc": "Gets width."}
              ],
              "pixelWand": [
                {"cName": "PixelSetColor", "javaName": "setColor", "kind": "PASS_FAIL",
                 "params": ["color"], "doc": "Sets color."}
              ],
              "drawingWand": [
                {"cName": "MagickDrawSetFillColor", "javaName": "setFillColor", "kind": "VOID_MUTATOR",
                 "params": ["fillColor"], "doc": "Sets fill."},
                {"cName": "MagickDrawSetStrokeAntialias", "javaName": "setStrokeAntialias", "kind": "VOID_MUTATOR",
                 "params": ["strokeAntialias"], "boolParams": ["strokeAntialias"], "doc": "Sets antialias."},
                {"cName": "MagickDrawAnnotation", "javaName": "annotation", "kind": "VOID_MUTATOR",
                 "params": ["x", "y", "text"], "stringParams": ["text"], "doc": "Draws text."}
              ]
            }
            """;

    @Test
    void parsesAstExcludesUnsafeSymbolsAndGeneratesSources(@TempDir Path tempDir) throws Exception {
        ParsedHeaderApi api = ClangAstParser.parse(SYNTHETIC_AST);
        assertThat(api.enums()).containsKey("FilterTypes");
        assertThat(api.enums().get("FilterTypes").constants()).hasSize(4);
        assertThat(api.enums().get("FilterTypes").constants().get(2).value()).isEqualTo(14);
        assertThat(api.enums().get("FilterTypes").constants().get(3).value()).isEqualTo(Integer.MIN_VALUE);
        assertThat(api.functions()).doesNotContainKey("ShouldIgnoreNonWandAfterIncludedFrom");
        assertThat(api.functions().get("SetMagickResourceLimit").params().get(1).kind()).isEqualTo(CTypeKind.INT64);
        assertThat(api.functions().get("MagickResizeImage").params().get(1).kind()).isEqualTo(CTypeKind.ULONG);
        assertThat(api.functions().get("MagickResizeImage").params().get(2).kind()).isEqualTo(CTypeKind.SIZE_T);
        assertThat(api.excluded()).extracting(CModel.ExcludedSymbol::cName)
                .containsExactlyInAnyOrder(
                        "FormatMagickString",
                        "MagickReadImageFile",
                        "MagickDisplayImage",
                        "GMPrivateHelper",
                        "PixelGetRedQuantum",
                        "PixelSetRedQuantum");

        WandApiManifest manifest = WandApiManifest.parse(VALID_MANIFEST);
        GenerationReport report = CodeGenerator.generate(api, manifest, tempDir);
        assertThat(report.enumCount()).isEqualTo(1);
        assertThat(report.rawFunctionCount()).isEqualTo(15);
        assertThat(report.wrappedMethodCount()).isEqualTo(11);
        assertThat(report.excludedCount()).isEqualTo(6);

        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/enums/FilterType.java"), StandardCharsets.UTF_8))
                .contains("LANCZOS(13)")
                .contains("BESSEL(14)")
                .contains("private static final FilterType[] VALUES = values();");
        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/raw/MagickCoreRawHandles.java"), StandardCharsets.UTF_8))
                .contains("ValueLayout.JAVA_LONG");
        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/raw/MagickWandRawHandles.java"), StandardCharsets.UTF_8))
                .contains("NativeBindings.C_ULONG")
                .contains("NativeBindings.C_SIZE_T");
        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/raw/MagickWandRaw.java"), StandardCharsets.UTF_8))
                .contains("long classVal");
        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/wand/MagickWandBase.java"), StandardCharsets.UTF_8))
                .contains("FilterType.UNDEFINED")
                .contains("must not be negative");
        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/wand/DrawingWandBase.java"), StandardCharsets.UTF_8))
                .contains("boolean strokeAntialias")
                .contains("public DrawingWand annotation(double x, double y, String text)")
                .contains("try (Arena scratch = Arena.ofConfined())");
    }

    @Test
    void handlesZeroFunctionTargetCleanly(@TempDir Path tempDir) throws Exception {
        ParsedHeaderApi emptyApi = new ParsedHeaderApi(Map.of(), Map.of(), List.of());
        WandApiManifest emptyManifest = WandApiManifest.parse("{}");
        CodeGenerator.generate(emptyApi, emptyManifest, tempDir);
        assertThat(Files.readString(tempDir.resolve("io/github/sokwelabs/gmagick4j/ffm/raw/MagickCoreRawHandles.java"), StandardCharsets.UTF_8))
                .contains("static final List<String> SYMBOLS = List.of();");
    }

    @Test
    void validatesManifestAndFailsOnMismatches() {
        ParsedHeaderApi api = ClangAstParser.parse(SYNTHETIC_AST);

        WandApiManifest missingEnum = WandApiManifest.parse("""
                {"enums": [{"cName": "NoSuchEnum", "javaName": "NoSuchEnum"}]}
                """);
        assertThatThrownBy(() -> missingEnum.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NoSuchEnum");

        WandApiManifest missingMethod = WandApiManifest.parse("""
                {"magickWand": [{"cName": "NoSuchFn", "javaName": "x", "kind": "VOID_MUTATOR", "params": [], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> missingMethod.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NoSuchFn");

        WandApiManifest wrongReceiver = WandApiManifest.parse("""
                {"magickWand": [{"cName": "MagickGetVersion", "javaName": "v", "kind": "CONST_STRING",
                                 "params": [], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> wrongReceiver.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expected receiver MagickWand *");

        WandApiManifest unhandledPointer = WandApiManifest.parse("""
                {"magickWand": [{"cName": "MagickBadRawPtr", "javaName": "bad", "kind": "VOID_MUTATOR",
                                 "params": ["out"], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> unhandledPointer.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unhandled raw pointer parameter");

        WandApiManifest wrongParams = WandApiManifest.parse("""
                {"enums": [{"cName": "FilterTypes", "javaName": "FilterType"}],
                 "magickWand": [{"cName": "MagickResizeImage", "javaName": "resize", "kind": "PASS_FAIL",
                                 "params": ["onlyOne"], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> wrongParams.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expected 4 parameter names");

        WandApiManifest wrongKind = WandApiManifest.parse("""
                {"magickWand": [{"cName": "MagickResetIterator", "javaName": "reset", "kind": "PASS_FAIL",
                                 "params": [], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> wrongKind.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("incompatible with return type");

        WandApiManifest nonCharOwnedString = WandApiManifest.parse("""
                {"magickWand": [{"cName": "MagickGetImageGeometry", "javaName": "g", "kind": "OWNED_STRING",
                                 "params": [], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> nonCharOwnedString.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("incompatible with return type");

        WandApiManifest unmappedEnum = WandApiManifest.parse("""
                {"magickWand": [{"cName": "MagickResizeImage", "javaName": "resize", "kind": "PASS_FAIL",
                                 "params": ["w", "h", "filter", "blur"], "doc": "d"}]}
                """);
        assertThatThrownBy(() -> unmappedEnum.validateAgainst(api))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unmapped enum FilterTypes");
    }

    @Test
    void handlesDuplicateEnumNamesAndDigitPrefixes() {
        Set<String> used = new LinkedHashSet<>();
        assertThat(CodeGenerator.toEnumConstantName("LanczosFilter", "FilterTypes", used)).isEqualTo("LANCZOS");
        assertThat(CodeGenerator.toEnumConstantName("LanczosFilter", "FilterTypes", used)).isEqualTo("LANCZOS_2");
        assertThat(CodeGenerator.toEnumConstantName("16Bit", "DepthType", used)).isEqualTo("V_16_BIT");
    }

    @Test
    void generatorMainRunsWithAstJsonFile(@TempDir Path tempDir) throws Exception {
        Path astFile = tempDir.resolve("ast.json");
        Path manifestFile = tempDir.resolve("manifest.json");
        Path outDir = tempDir.resolve("out");
        Files.writeString(astFile, SYNTHETIC_AST, StandardCharsets.UTF_8);
        Files.writeString(manifestFile, VALID_MANIFEST, StandardCharsets.UTF_8);

        GeneratorMain.main(new String[] {
                "--ast-json", astFile.toString(),
                "--manifest", manifestFile.toString(),
                "--output", outDir.toString()
        });
        assertThat(outDir.resolve("io/github/sokwelabs/gmagick4j/ffm/enums/FilterType.java")).exists();
        assertThat(outDir.resolve("io/github/sokwelabs/gmagick4j/ffm/raw/MagickCoreRaw.java")).exists();
        assertThat(outDir.resolve("io/github/sokwelabs/gmagick4j/ffm/wand/MagickWandBase.java")).exists();

        assertThatThrownBy(() -> GeneratorMain.main(new String[] { "--bogus" }))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GeneratorMain.main(new String[] { "--ast-json" }))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
