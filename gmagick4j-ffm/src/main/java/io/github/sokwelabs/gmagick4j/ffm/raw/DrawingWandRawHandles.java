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
package io.github.sokwelabs.gmagick4j.ffm.raw;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Package-private lazy downcall holders for {@code DrawingWandRawHandles}. */
final class DrawingWandRawHandles {
    static final List<String> SYMBOLS = List.of(
            "MagickCloneDrawingWand",
            "MagickDestroyDrawingWand",
            "MagickDrawAffine",
            "MagickDrawAllocateWand",
            "MagickDrawAnnotation",
            "MagickDrawArc",
            "MagickDrawBezier",
            "MagickDrawCircle",
            "MagickDrawClearException",
            "MagickDrawColor",
            "MagickDrawComment",
            "MagickDrawComposite",
            "MagickDrawEllipse",
            "MagickDrawGetClipPath",
            "MagickDrawGetClipRule",
            "MagickDrawGetClipUnits",
            "MagickDrawGetException",
            "MagickDrawGetFillColor",
            "MagickDrawGetFillOpacity",
            "MagickDrawGetFillRule",
            "MagickDrawGetFont",
            "MagickDrawGetFontFamily",
            "MagickDrawGetFontSize",
            "MagickDrawGetFontStretch",
            "MagickDrawGetFontStyle",
            "MagickDrawGetFontWeight",
            "MagickDrawGetGravity",
            "MagickDrawGetStrokeAntialias",
            "MagickDrawGetStrokeColor",
            "MagickDrawGetStrokeDashArray",
            "MagickDrawGetStrokeDashOffset",
            "MagickDrawGetStrokeLineCap",
            "MagickDrawGetStrokeLineJoin",
            "MagickDrawGetStrokeMiterLimit",
            "MagickDrawGetStrokeOpacity",
            "MagickDrawGetStrokeWidth",
            "MagickDrawGetTextAntialias",
            "MagickDrawGetTextDecoration",
            "MagickDrawGetTextEncoding",
            "MagickDrawGetTextUnderColor",
            "MagickDrawLine",
            "MagickDrawMatte",
            "MagickDrawPathClose",
            "MagickDrawPathCurveToAbsolute",
            "MagickDrawPathCurveToQuadraticBezierAbsolute",
            "MagickDrawPathCurveToQuadraticBezierRelative",
            "MagickDrawPathCurveToQuadraticBezierSmoothAbsolute",
            "MagickDrawPathCurveToQuadraticBezierSmoothRelative",
            "MagickDrawPathCurveToRelative",
            "MagickDrawPathCurveToSmoothAbsolute",
            "MagickDrawPathCurveToSmoothRelative",
            "MagickDrawPathEllipticArcAbsolute",
            "MagickDrawPathEllipticArcRelative",
            "MagickDrawPathFinish",
            "MagickDrawPathLineToAbsolute",
            "MagickDrawPathLineToHorizontalAbsolute",
            "MagickDrawPathLineToHorizontalRelative",
            "MagickDrawPathLineToRelative",
            "MagickDrawPathLineToVerticalAbsolute",
            "MagickDrawPathLineToVerticalRelative",
            "MagickDrawPathMoveToAbsolute",
            "MagickDrawPathMoveToRelative",
            "MagickDrawPathStart",
            "MagickDrawPeekGraphicContext",
            "MagickDrawPoint",
            "MagickDrawPolygon",
            "MagickDrawPolyline",
            "MagickDrawPopClipPath",
            "MagickDrawPopDefs",
            "MagickDrawPopGraphicContext",
            "MagickDrawPopPattern",
            "MagickDrawPushClipPath",
            "MagickDrawPushDefs",
            "MagickDrawPushGraphicContext",
            "MagickDrawPushPattern",
            "MagickDrawRectangle",
            "MagickDrawRender",
            "MagickDrawRotate",
            "MagickDrawRoundRectangle",
            "MagickDrawScale",
            "MagickDrawSetClipPath",
            "MagickDrawSetClipRule",
            "MagickDrawSetClipUnits",
            "MagickDrawSetFillColor",
            "MagickDrawSetFillOpacity",
            "MagickDrawSetFillPatternURL",
            "MagickDrawSetFillRule",
            "MagickDrawSetFont",
            "MagickDrawSetFontFamily",
            "MagickDrawSetFontSize",
            "MagickDrawSetFontStretch",
            "MagickDrawSetFontStyle",
            "MagickDrawSetFontWeight",
            "MagickDrawSetGravity",
            "MagickDrawSetStrokeAntialias",
            "MagickDrawSetStrokeColor",
            "MagickDrawSetStrokeDashArray",
            "MagickDrawSetStrokeDashOffset",
            "MagickDrawSetStrokeLineCap",
            "MagickDrawSetStrokeLineJoin",
            "MagickDrawSetStrokeMiterLimit",
            "MagickDrawSetStrokeOpacity",
            "MagickDrawSetStrokePatternURL",
            "MagickDrawSetStrokeWidth",
            "MagickDrawSetTextAntialias",
            "MagickDrawSetTextDecoration",
            "MagickDrawSetTextEncoding",
            "MagickDrawSetTextUnderColor",
            "MagickDrawSetViewbox",
            "MagickDrawSkewX",
            "MagickDrawSkewY",
            "MagickDrawTranslate",
            "MagickNewDrawingWand");

    private DrawingWandRawHandles() {
    }

    static MethodHandle resolve(String cName) {
        MethodHandle h0 = resolvePart0(cName);
        if (h0 != null) {
            return h0;
        }
        MethodHandle h1 = resolvePart1(cName);
        if (h1 != null) {
            return h1;
        }
        throw new IllegalArgumentException("Unknown symbol: " + cName);
    }

    static @Nullable MethodHandle resolvePart0(String cName) {
        return switch (cName) {
            case "MagickCloneDrawingWand" -> MagickCloneDrawingWandHolder.MH;
            case "MagickDestroyDrawingWand" -> MagickDestroyDrawingWandHolder.MH;
            case "MagickDrawAffine" -> MagickDrawAffineHolder.MH;
            case "MagickDrawAllocateWand" -> MagickDrawAllocateWandHolder.MH;
            case "MagickDrawAnnotation" -> MagickDrawAnnotationHolder.MH;
            case "MagickDrawArc" -> MagickDrawArcHolder.MH;
            case "MagickDrawBezier" -> MagickDrawBezierHolder.MH;
            case "MagickDrawCircle" -> MagickDrawCircleHolder.MH;
            case "MagickDrawClearException" -> MagickDrawClearExceptionHolder.MH;
            case "MagickDrawColor" -> MagickDrawColorHolder.MH;
            case "MagickDrawComment" -> MagickDrawCommentHolder.MH;
            case "MagickDrawComposite" -> MagickDrawCompositeHolder.MH;
            case "MagickDrawEllipse" -> MagickDrawEllipseHolder.MH;
            case "MagickDrawGetClipPath" -> MagickDrawGetClipPathHolder.MH;
            case "MagickDrawGetClipRule" -> MagickDrawGetClipRuleHolder.MH;
            case "MagickDrawGetClipUnits" -> MagickDrawGetClipUnitsHolder.MH;
            case "MagickDrawGetException" -> MagickDrawGetExceptionHolder.MH;
            case "MagickDrawGetFillColor" -> MagickDrawGetFillColorHolder.MH;
            case "MagickDrawGetFillOpacity" -> MagickDrawGetFillOpacityHolder.MH;
            case "MagickDrawGetFillRule" -> MagickDrawGetFillRuleHolder.MH;
            case "MagickDrawGetFont" -> MagickDrawGetFontHolder.MH;
            case "MagickDrawGetFontFamily" -> MagickDrawGetFontFamilyHolder.MH;
            case "MagickDrawGetFontSize" -> MagickDrawGetFontSizeHolder.MH;
            case "MagickDrawGetFontStretch" -> MagickDrawGetFontStretchHolder.MH;
            case "MagickDrawGetFontStyle" -> MagickDrawGetFontStyleHolder.MH;
            case "MagickDrawGetFontWeight" -> MagickDrawGetFontWeightHolder.MH;
            case "MagickDrawGetGravity" -> MagickDrawGetGravityHolder.MH;
            case "MagickDrawGetStrokeAntialias" -> MagickDrawGetStrokeAntialiasHolder.MH;
            case "MagickDrawGetStrokeColor" -> MagickDrawGetStrokeColorHolder.MH;
            case "MagickDrawGetStrokeDashArray" -> MagickDrawGetStrokeDashArrayHolder.MH;
            case "MagickDrawGetStrokeDashOffset" -> MagickDrawGetStrokeDashOffsetHolder.MH;
            case "MagickDrawGetStrokeLineCap" -> MagickDrawGetStrokeLineCapHolder.MH;
            case "MagickDrawGetStrokeLineJoin" -> MagickDrawGetStrokeLineJoinHolder.MH;
            case "MagickDrawGetStrokeMiterLimit" -> MagickDrawGetStrokeMiterLimitHolder.MH;
            case "MagickDrawGetStrokeOpacity" -> MagickDrawGetStrokeOpacityHolder.MH;
            case "MagickDrawGetStrokeWidth" -> MagickDrawGetStrokeWidthHolder.MH;
            case "MagickDrawGetTextAntialias" -> MagickDrawGetTextAntialiasHolder.MH;
            case "MagickDrawGetTextDecoration" -> MagickDrawGetTextDecorationHolder.MH;
            case "MagickDrawGetTextEncoding" -> MagickDrawGetTextEncodingHolder.MH;
            case "MagickDrawGetTextUnderColor" -> MagickDrawGetTextUnderColorHolder.MH;
            case "MagickDrawLine" -> MagickDrawLineHolder.MH;
            case "MagickDrawMatte" -> MagickDrawMatteHolder.MH;
            case "MagickDrawPathClose" -> MagickDrawPathCloseHolder.MH;
            case "MagickDrawPathCurveToAbsolute" -> MagickDrawPathCurveToAbsoluteHolder.MH;
            case "MagickDrawPathCurveToQuadraticBezierAbsolute" -> MagickDrawPathCurveToQuadraticBezierAbsoluteHolder.MH;
            case "MagickDrawPathCurveToQuadraticBezierRelative" -> MagickDrawPathCurveToQuadraticBezierRelativeHolder.MH;
            case "MagickDrawPathCurveToQuadraticBezierSmoothAbsolute"
                    -> MagickDrawPathCurveToQuadraticBezierSmoothAbsoluteHolder.MH;
            case "MagickDrawPathCurveToQuadraticBezierSmoothRelative"
                    -> MagickDrawPathCurveToQuadraticBezierSmoothRelativeHolder.MH;
            case "MagickDrawPathCurveToRelative" -> MagickDrawPathCurveToRelativeHolder.MH;
            case "MagickDrawPathCurveToSmoothAbsolute" -> MagickDrawPathCurveToSmoothAbsoluteHolder.MH;
            case "MagickDrawPathCurveToSmoothRelative" -> MagickDrawPathCurveToSmoothRelativeHolder.MH;
            case "MagickDrawPathEllipticArcAbsolute" -> MagickDrawPathEllipticArcAbsoluteHolder.MH;
            case "MagickDrawPathEllipticArcRelative" -> MagickDrawPathEllipticArcRelativeHolder.MH;
            case "MagickDrawPathFinish" -> MagickDrawPathFinishHolder.MH;
            case "MagickDrawPathLineToAbsolute" -> MagickDrawPathLineToAbsoluteHolder.MH;
            case "MagickDrawPathLineToHorizontalAbsolute" -> MagickDrawPathLineToHorizontalAbsoluteHolder.MH;
            case "MagickDrawPathLineToHorizontalRelative" -> MagickDrawPathLineToHorizontalRelativeHolder.MH;
            case "MagickDrawPathLineToRelative" -> MagickDrawPathLineToRelativeHolder.MH;
            case "MagickDrawPathLineToVerticalAbsolute" -> MagickDrawPathLineToVerticalAbsoluteHolder.MH;
            case "MagickDrawPathLineToVerticalRelative" -> MagickDrawPathLineToVerticalRelativeHolder.MH;
            case "MagickDrawPathMoveToAbsolute" -> MagickDrawPathMoveToAbsoluteHolder.MH;
            case "MagickDrawPathMoveToRelative" -> MagickDrawPathMoveToRelativeHolder.MH;
            case "MagickDrawPathStart" -> MagickDrawPathStartHolder.MH;
            case "MagickDrawPeekGraphicContext" -> MagickDrawPeekGraphicContextHolder.MH;
            case "MagickDrawPoint" -> MagickDrawPointHolder.MH;
            case "MagickDrawPolygon" -> MagickDrawPolygonHolder.MH;
            case "MagickDrawPolyline" -> MagickDrawPolylineHolder.MH;
            case "MagickDrawPopClipPath" -> MagickDrawPopClipPathHolder.MH;
            case "MagickDrawPopDefs" -> MagickDrawPopDefsHolder.MH;
            case "MagickDrawPopGraphicContext" -> MagickDrawPopGraphicContextHolder.MH;
            case "MagickDrawPopPattern" -> MagickDrawPopPatternHolder.MH;
            case "MagickDrawPushClipPath" -> MagickDrawPushClipPathHolder.MH;
            case "MagickDrawPushDefs" -> MagickDrawPushDefsHolder.MH;
            case "MagickDrawPushGraphicContext" -> MagickDrawPushGraphicContextHolder.MH;
            case "MagickDrawPushPattern" -> MagickDrawPushPatternHolder.MH;
            case "MagickDrawRectangle" -> MagickDrawRectangleHolder.MH;
            case "MagickDrawRender" -> MagickDrawRenderHolder.MH;
            case "MagickDrawRotate" -> MagickDrawRotateHolder.MH;
            case "MagickDrawRoundRectangle" -> MagickDrawRoundRectangleHolder.MH;
            case "MagickDrawScale" -> MagickDrawScaleHolder.MH;
            case "MagickDrawSetClipPath" -> MagickDrawSetClipPathHolder.MH;
            case "MagickDrawSetClipRule" -> MagickDrawSetClipRuleHolder.MH;
            case "MagickDrawSetClipUnits" -> MagickDrawSetClipUnitsHolder.MH;
            case "MagickDrawSetFillColor" -> MagickDrawSetFillColorHolder.MH;
            case "MagickDrawSetFillOpacity" -> MagickDrawSetFillOpacityHolder.MH;
            case "MagickDrawSetFillPatternURL" -> MagickDrawSetFillPatternURLHolder.MH;
            case "MagickDrawSetFillRule" -> MagickDrawSetFillRuleHolder.MH;
            case "MagickDrawSetFont" -> MagickDrawSetFontHolder.MH;
            case "MagickDrawSetFontFamily" -> MagickDrawSetFontFamilyHolder.MH;
            case "MagickDrawSetFontSize" -> MagickDrawSetFontSizeHolder.MH;
            case "MagickDrawSetFontStretch" -> MagickDrawSetFontStretchHolder.MH;
            case "MagickDrawSetFontStyle" -> MagickDrawSetFontStyleHolder.MH;
            case "MagickDrawSetFontWeight" -> MagickDrawSetFontWeightHolder.MH;
            case "MagickDrawSetGravity" -> MagickDrawSetGravityHolder.MH;
            case "MagickDrawSetStrokeAntialias" -> MagickDrawSetStrokeAntialiasHolder.MH;
            case "MagickDrawSetStrokeColor" -> MagickDrawSetStrokeColorHolder.MH;
            case "MagickDrawSetStrokeDashArray" -> MagickDrawSetStrokeDashArrayHolder.MH;
            case "MagickDrawSetStrokeDashOffset" -> MagickDrawSetStrokeDashOffsetHolder.MH;
            case "MagickDrawSetStrokeLineCap" -> MagickDrawSetStrokeLineCapHolder.MH;
            case "MagickDrawSetStrokeLineJoin" -> MagickDrawSetStrokeLineJoinHolder.MH;
            default -> null;
        };
    }

    static @Nullable MethodHandle resolvePart1(String cName) {
        return switch (cName) {
            case "MagickDrawSetStrokeMiterLimit" -> MagickDrawSetStrokeMiterLimitHolder.MH;
            case "MagickDrawSetStrokeOpacity" -> MagickDrawSetStrokeOpacityHolder.MH;
            case "MagickDrawSetStrokePatternURL" -> MagickDrawSetStrokePatternURLHolder.MH;
            case "MagickDrawSetStrokeWidth" -> MagickDrawSetStrokeWidthHolder.MH;
            case "MagickDrawSetTextAntialias" -> MagickDrawSetTextAntialiasHolder.MH;
            case "MagickDrawSetTextDecoration" -> MagickDrawSetTextDecorationHolder.MH;
            case "MagickDrawSetTextEncoding" -> MagickDrawSetTextEncodingHolder.MH;
            case "MagickDrawSetTextUnderColor" -> MagickDrawSetTextUnderColorHolder.MH;
            case "MagickDrawSetViewbox" -> MagickDrawSetViewboxHolder.MH;
            case "MagickDrawSkewX" -> MagickDrawSkewXHolder.MH;
            case "MagickDrawSkewY" -> MagickDrawSkewYHolder.MH;
            case "MagickDrawTranslate" -> MagickDrawTranslateHolder.MH;
            case "MagickNewDrawingWand" -> MagickNewDrawingWandHolder.MH;
            default -> null;
        };
    }
    static final class MagickCloneDrawingWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCloneDrawingWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDestroyDrawingWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDestroyDrawingWand",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawAffineHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawAffine",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawAllocateWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawAllocateWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawAnnotationHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawAnnotation",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.ADDRESS));
    }
    static final class MagickDrawArcHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawArc",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawBezierHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawBezier",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickDrawCircleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawCircle",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawClearExceptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawClearException",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawColor",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickDrawCommentHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawComment",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawCompositeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawComposite",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.ADDRESS));
    }
    static final class MagickDrawEllipseHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawEllipse",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawGetClipPathHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetClipPath",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetClipRuleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetClipRule",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetClipUnitsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetClipUnits",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetExceptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetException",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFillColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFillColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFillOpacityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFillOpacity",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFillRuleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFillRule",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFontHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFont",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFontFamilyHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFontFamily",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFontSizeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFontSize",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFontStretchHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFontStretch",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFontStyleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFontStyle",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetFontWeightHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetFontWeight",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetGravityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetGravity",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeAntialiasHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeAntialias",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeDashArrayHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeDashArray",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeDashOffsetHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeDashOffset",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeLineCapHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeLineCap",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeLineJoinHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeLineJoin",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeMiterLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeMiterLimit",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeOpacityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeOpacity",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetStrokeWidthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetStrokeWidth",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetTextAntialiasHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetTextAntialias",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetTextDecorationHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetTextDecoration",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetTextEncodingHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetTextEncoding",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawGetTextUnderColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawGetTextUnderColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawLineHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawLine",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawMatteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawMatte",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickDrawPathCloseHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathClose",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPathCurveToAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToAbsolute",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToQuadraticBezierAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToQuadraticBezierAbsolute",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToQuadraticBezierRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToQuadraticBezierRelative",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToQuadraticBezierSmoothAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToQuadraticBezierSmoothAbsolute",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToQuadraticBezierSmoothRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToQuadraticBezierSmoothRelative",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToRelative",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToSmoothAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToSmoothAbsolute",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathCurveToSmoothRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathCurveToSmoothRelative",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathEllipticArcAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathEllipticArcAbsolute",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathEllipticArcRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathEllipticArcRelative",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathFinishHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathFinish",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPathLineToAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathLineToAbsolute",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathLineToHorizontalAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathLineToHorizontalAbsolute",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathLineToHorizontalRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathLineToHorizontalRelative",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathLineToRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathLineToRelative",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathLineToVerticalAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathLineToVerticalAbsolute",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathLineToVerticalRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathLineToVerticalRelative",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathMoveToAbsoluteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathMoveToAbsolute",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathMoveToRelativeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathMoveToRelative",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPathStartHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPathStart",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPeekGraphicContextHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPeekGraphicContext",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawPointHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPoint",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawPolygonHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPolygon",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickDrawPolylineHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPolyline",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickDrawPopClipPathHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPopClipPath",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPopDefsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPopDefs",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPopGraphicContextHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPopGraphicContext",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPopPatternHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPopPattern",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPushClipPathHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPushClipPath",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawPushDefsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPushDefs",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPushGraphicContextHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPushGraphicContext",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickDrawPushPatternHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawPushPattern",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawRectangleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawRectangle",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawRenderHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawRender",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawRotateHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawRotate",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawRoundRectangleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawRoundRectangle",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawScaleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawScale",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSetClipPathHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetClipPath",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetClipRuleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetClipRule",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetClipUnitsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetClipUnits",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetFillColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFillColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetFillOpacityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFillOpacity",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSetFillPatternURLHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFillPatternURL",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetFillRuleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFillRule",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetFontHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFont",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetFontFamilyHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFontFamily",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetFontSizeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFontSize",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSetFontStretchHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFontStretch",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetFontStyleHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFontStyle",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetFontWeightHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetFontWeight",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickDrawSetGravityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetGravity",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetStrokeAntialiasHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeAntialias",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetStrokeColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetStrokeDashArrayHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeDashArray",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetStrokeDashOffsetHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeDashOffset",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSetStrokeLineCapHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeLineCap",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetStrokeLineJoinHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeLineJoin",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetStrokeMiterLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeMiterLimit",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickDrawSetStrokeOpacityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeOpacity",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSetStrokePatternURLHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokePatternURL",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetStrokeWidthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetStrokeWidth",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSetTextAntialiasHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetTextAntialias",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetTextDecorationHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetTextDecoration",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickDrawSetTextEncodingHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetTextEncoding",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetTextUnderColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetTextUnderColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDrawSetViewboxHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSetViewbox",
                FunctionDescriptor.ofVoid(
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG));
    }
    static final class MagickDrawSkewXHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSkewX",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawSkewYHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawSkewY",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickDrawTranslateHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawTranslate",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickNewDrawingWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickNewDrawingWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
}
