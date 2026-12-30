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

/** Package-private lazy downcall holders for {@code MagickWandRawHandles}. */
final class MagickWandRawHandles {
    static final List<String> SYMBOLS = List.of(
            "CloneMagickWand",
            "CopyMagickString",
            "DestroyMagickWand",
            "MagickAdaptiveThresholdImage",
            "MagickAddImage",
            "MagickAddNoiseImage",
            "MagickAffineTransformImage",
            "MagickAnnotateImage",
            "MagickAppendImages",
            "MagickAutoOrientImage",
            "MagickAverageImages",
            "MagickBlackThresholdImage",
            "MagickBlurImage",
            "MagickBorderImage",
            "MagickCdlImage",
            "MagickCharcoalImage",
            "MagickChopImage",
            "MagickClearException",
            "MagickClipImage",
            "MagickClipPathImage",
            "MagickCoalesceImages",
            "MagickColorFloodfillImage",
            "MagickColorizeImage",
            "MagickCommentImage",
            "MagickCompareImageChannels",
            "MagickCompareImages",
            "MagickCompositeImage",
            "MagickContrastImage",
            "MagickConvolveImage",
            "MagickCropImage",
            "MagickCycleColormapImage",
            "MagickDeconstructImages",
            "MagickDescribeImage",
            "MagickDespeckleImage",
            "MagickDrawImage",
            "MagickEdgeImage",
            "MagickEmbossImage",
            "MagickEnhanceImage",
            "MagickEqualizeImage",
            "MagickExtentImage",
            "MagickFlattenImages",
            "MagickFlipImage",
            "MagickFlopImage",
            "MagickFrameImage",
            "MagickFxImage",
            "MagickFxImageChannel",
            "MagickGammaImage",
            "MagickGammaImageChannel",
            "MagickGetConfigureInfo",
            "MagickGetCopyright",
            "MagickGetException",
            "MagickGetFilename",
            "MagickGetHomeURL",
            "MagickGetImage",
            "MagickGetImageAttribute",
            "MagickGetImageBackgroundColor",
            "MagickGetImageBluePrimary",
            "MagickGetImageBorderColor",
            "MagickGetImageBoundingBox",
            "MagickGetImageChannelDepth",
            "MagickGetImageChannelExtrema",
            "MagickGetImageChannelMean",
            "MagickGetImageColormapColor",
            "MagickGetImageColors",
            "MagickGetImageColorspace",
            "MagickGetImageCompose",
            "MagickGetImageCompression",
            "MagickGetImageDelay",
            "MagickGetImageDepth",
            "MagickGetImageDispose",
            "MagickGetImageExtrema",
            "MagickGetImageFilename",
            "MagickGetImageFormat",
            "MagickGetImageFuzz",
            "MagickGetImageGamma",
            "MagickGetImageGeometry",
            "MagickGetImageGravity",
            "MagickGetImageGreenPrimary",
            "MagickGetImageHeight",
            "MagickGetImageHistogram",
            "MagickGetImageIndex",
            "MagickGetImageInterlaceScheme",
            "MagickGetImageIterations",
            "MagickGetImageMatte",
            "MagickGetImageMatteColor",
            "MagickGetImageOrientation",
            "MagickGetImagePage",
            "MagickGetImagePixels",
            "MagickGetImageProfile",
            "MagickGetImageRedPrimary",
            "MagickGetImageRenderingIntent",
            "MagickGetImageResolution",
            "MagickGetImageSavedType",
            "MagickGetImageScene",
            "MagickGetImageSignature",
            "MagickGetImageSize",
            "MagickGetImageType",
            "MagickGetImageUnits",
            "MagickGetImageVirtualPixelMethod",
            "MagickGetImageWhitePoint",
            "MagickGetImageWidth",
            "MagickGetNumberImages",
            "MagickGetPackageName",
            "MagickGetQuantumDepth",
            "MagickGetReleaseDate",
            "MagickGetResourceLimit",
            "MagickGetSamplingFactors",
            "MagickGetSize",
            "MagickGetVersion",
            "MagickHaldClutImage",
            "MagickHasColormap",
            "MagickHasNextImage",
            "MagickHasPreviousImage",
            "MagickImplodeImage",
            "MagickIsGrayImage",
            "MagickIsMonochromeImage",
            "MagickIsOpaqueImage",
            "MagickIsPaletteImage",
            "MagickLabelImage",
            "MagickLevelImage",
            "MagickLevelImageChannel",
            "MagickMagnifyImage",
            "MagickMapImage",
            "MagickMedianFilterImage",
            "MagickMinifyImage",
            "MagickModulateImage",
            "MagickMontageImage",
            "MagickMorphImages",
            "MagickMosaicImages",
            "MagickMotionBlurImage",
            "MagickNegateImage",
            "MagickNegateImageChannel",
            "MagickNextImage",
            "MagickNormalizeImage",
            "MagickOilPaintImage",
            "MagickOpaqueImage",
            "MagickOperatorImageChannel",
            "MagickPingImage",
            "MagickPreviewImages",
            "MagickPreviousImage",
            "MagickProfileImage",
            "MagickQuantizeImage",
            "MagickQuantizeImages",
            "MagickQueryFontMetrics",
            "MagickQueryFonts",
            "MagickQueryFormats",
            "MagickRadialBlurImage",
            "MagickRaiseImage",
            "MagickReadImage",
            "MagickReadImageBlob",
            "MagickReduceNoiseImage",
            "MagickRelinquishMemory",
            "MagickRemoveImage",
            "MagickRemoveImageOption",
            "MagickRemoveImageProfile",
            "MagickResampleImage",
            "MagickResetIterator",
            "MagickResizeImage",
            "MagickRollImage",
            "MagickRotateImage",
            "MagickSampleImage",
            "MagickScaleImage",
            "MagickSeparateImageChannel",
            "MagickSetBackgroundColor",
            "MagickSetCompressionQuality",
            "MagickSetDepth",
            "MagickSetFilename",
            "MagickSetFormat",
            "MagickSetImage",
            "MagickSetImageAttribute",
            "MagickSetImageBackgroundColor",
            "MagickSetImageBluePrimary",
            "MagickSetImageBorderColor",
            "MagickSetImageChannelDepth",
            "MagickSetImageColormapColor",
            "MagickSetImageColorspace",
            "MagickSetImageCompose",
            "MagickSetImageCompression",
            "MagickSetImageDelay",
            "MagickSetImageDepth",
            "MagickSetImageDispose",
            "MagickSetImageFilename",
            "MagickSetImageFormat",
            "MagickSetImageFuzz",
            "MagickSetImageGamma",
            "MagickSetImageGeometry",
            "MagickSetImageGravity",
            "MagickSetImageGreenPrimary",
            "MagickSetImageIndex",
            "MagickSetImageInterlaceScheme",
            "MagickSetImageIterations",
            "MagickSetImageMatte",
            "MagickSetImageMatteColor",
            "MagickSetImageOption",
            "MagickSetImageOrientation",
            "MagickSetImagePage",
            "MagickSetImagePixels",
            "MagickSetImageProfile",
            "MagickSetImageRedPrimary",
            "MagickSetImageRenderingIntent",
            "MagickSetImageResolution",
            "MagickSetImageSavedType",
            "MagickSetImageScene",
            "MagickSetImageType",
            "MagickSetImageUnits",
            "MagickSetImageVirtualPixelMethod",
            "MagickSetImageWhitePoint",
            "MagickSetInterlaceScheme",
            "MagickSetPassphrase",
            "MagickSetResolution",
            "MagickSetResolutionUnits",
            "MagickSetResourceLimit",
            "MagickSetSamplingFactors",
            "MagickSetSize",
            "MagickSharpenImage",
            "MagickShaveImage",
            "MagickShearImage",
            "MagickSolarizeImage",
            "MagickSpreadImage",
            "MagickSteganoImage",
            "MagickStereoImage",
            "MagickStripImage",
            "MagickSwirlImage",
            "MagickTextureImage",
            "MagickThresholdImage",
            "MagickThresholdImageChannel",
            "MagickTintImage",
            "MagickTransformImage",
            "MagickTrimImage",
            "MagickUnsharpMaskImage",
            "MagickWaveImage",
            "MagickWhiteThresholdImage",
            "MagickWriteImage",
            "MagickWriteImageBlob",
            "MagickWriteImages",
            "NewMagickWand");

    private MagickWandRawHandles() {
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
        MethodHandle h2 = resolvePart2(cName);
        if (h2 != null) {
            return h2;
        }
        throw new IllegalArgumentException("Unknown symbol: " + cName);
    }

    static @Nullable MethodHandle resolvePart0(String cName) {
        return switch (cName) {
            case "CloneMagickWand" -> CloneMagickWandHolder.MH;
            case "CopyMagickString" -> CopyMagickStringHolder.MH;
            case "DestroyMagickWand" -> DestroyMagickWandHolder.MH;
            case "MagickAdaptiveThresholdImage" -> MagickAdaptiveThresholdImageHolder.MH;
            case "MagickAddImage" -> MagickAddImageHolder.MH;
            case "MagickAddNoiseImage" -> MagickAddNoiseImageHolder.MH;
            case "MagickAffineTransformImage" -> MagickAffineTransformImageHolder.MH;
            case "MagickAnnotateImage" -> MagickAnnotateImageHolder.MH;
            case "MagickAppendImages" -> MagickAppendImagesHolder.MH;
            case "MagickAutoOrientImage" -> MagickAutoOrientImageHolder.MH;
            case "MagickAverageImages" -> MagickAverageImagesHolder.MH;
            case "MagickBlackThresholdImage" -> MagickBlackThresholdImageHolder.MH;
            case "MagickBlurImage" -> MagickBlurImageHolder.MH;
            case "MagickBorderImage" -> MagickBorderImageHolder.MH;
            case "MagickCdlImage" -> MagickCdlImageHolder.MH;
            case "MagickCharcoalImage" -> MagickCharcoalImageHolder.MH;
            case "MagickChopImage" -> MagickChopImageHolder.MH;
            case "MagickClearException" -> MagickClearExceptionHolder.MH;
            case "MagickClipImage" -> MagickClipImageHolder.MH;
            case "MagickClipPathImage" -> MagickClipPathImageHolder.MH;
            case "MagickCoalesceImages" -> MagickCoalesceImagesHolder.MH;
            case "MagickColorFloodfillImage" -> MagickColorFloodfillImageHolder.MH;
            case "MagickColorizeImage" -> MagickColorizeImageHolder.MH;
            case "MagickCommentImage" -> MagickCommentImageHolder.MH;
            case "MagickCompareImageChannels" -> MagickCompareImageChannelsHolder.MH;
            case "MagickCompareImages" -> MagickCompareImagesHolder.MH;
            case "MagickCompositeImage" -> MagickCompositeImageHolder.MH;
            case "MagickContrastImage" -> MagickContrastImageHolder.MH;
            case "MagickConvolveImage" -> MagickConvolveImageHolder.MH;
            case "MagickCropImage" -> MagickCropImageHolder.MH;
            case "MagickCycleColormapImage" -> MagickCycleColormapImageHolder.MH;
            case "MagickDeconstructImages" -> MagickDeconstructImagesHolder.MH;
            case "MagickDescribeImage" -> MagickDescribeImageHolder.MH;
            case "MagickDespeckleImage" -> MagickDespeckleImageHolder.MH;
            case "MagickDrawImage" -> MagickDrawImageHolder.MH;
            case "MagickEdgeImage" -> MagickEdgeImageHolder.MH;
            case "MagickEmbossImage" -> MagickEmbossImageHolder.MH;
            case "MagickEnhanceImage" -> MagickEnhanceImageHolder.MH;
            case "MagickEqualizeImage" -> MagickEqualizeImageHolder.MH;
            case "MagickExtentImage" -> MagickExtentImageHolder.MH;
            case "MagickFlattenImages" -> MagickFlattenImagesHolder.MH;
            case "MagickFlipImage" -> MagickFlipImageHolder.MH;
            case "MagickFlopImage" -> MagickFlopImageHolder.MH;
            case "MagickFrameImage" -> MagickFrameImageHolder.MH;
            case "MagickFxImage" -> MagickFxImageHolder.MH;
            case "MagickFxImageChannel" -> MagickFxImageChannelHolder.MH;
            case "MagickGammaImage" -> MagickGammaImageHolder.MH;
            case "MagickGammaImageChannel" -> MagickGammaImageChannelHolder.MH;
            case "MagickGetConfigureInfo" -> MagickGetConfigureInfoHolder.MH;
            case "MagickGetCopyright" -> MagickGetCopyrightHolder.MH;
            case "MagickGetException" -> MagickGetExceptionHolder.MH;
            case "MagickGetFilename" -> MagickGetFilenameHolder.MH;
            case "MagickGetHomeURL" -> MagickGetHomeURLHolder.MH;
            case "MagickGetImage" -> MagickGetImageHolder.MH;
            case "MagickGetImageAttribute" -> MagickGetImageAttributeHolder.MH;
            case "MagickGetImageBackgroundColor" -> MagickGetImageBackgroundColorHolder.MH;
            case "MagickGetImageBluePrimary" -> MagickGetImageBluePrimaryHolder.MH;
            case "MagickGetImageBorderColor" -> MagickGetImageBorderColorHolder.MH;
            case "MagickGetImageBoundingBox" -> MagickGetImageBoundingBoxHolder.MH;
            case "MagickGetImageChannelDepth" -> MagickGetImageChannelDepthHolder.MH;
            case "MagickGetImageChannelExtrema" -> MagickGetImageChannelExtremaHolder.MH;
            case "MagickGetImageChannelMean" -> MagickGetImageChannelMeanHolder.MH;
            case "MagickGetImageColormapColor" -> MagickGetImageColormapColorHolder.MH;
            case "MagickGetImageColors" -> MagickGetImageColorsHolder.MH;
            case "MagickGetImageColorspace" -> MagickGetImageColorspaceHolder.MH;
            case "MagickGetImageCompose" -> MagickGetImageComposeHolder.MH;
            case "MagickGetImageCompression" -> MagickGetImageCompressionHolder.MH;
            case "MagickGetImageDelay" -> MagickGetImageDelayHolder.MH;
            case "MagickGetImageDepth" -> MagickGetImageDepthHolder.MH;
            case "MagickGetImageDispose" -> MagickGetImageDisposeHolder.MH;
            case "MagickGetImageExtrema" -> MagickGetImageExtremaHolder.MH;
            case "MagickGetImageFilename" -> MagickGetImageFilenameHolder.MH;
            case "MagickGetImageFormat" -> MagickGetImageFormatHolder.MH;
            case "MagickGetImageFuzz" -> MagickGetImageFuzzHolder.MH;
            case "MagickGetImageGamma" -> MagickGetImageGammaHolder.MH;
            case "MagickGetImageGeometry" -> MagickGetImageGeometryHolder.MH;
            case "MagickGetImageGravity" -> MagickGetImageGravityHolder.MH;
            case "MagickGetImageGreenPrimary" -> MagickGetImageGreenPrimaryHolder.MH;
            case "MagickGetImageHeight" -> MagickGetImageHeightHolder.MH;
            case "MagickGetImageHistogram" -> MagickGetImageHistogramHolder.MH;
            case "MagickGetImageIndex" -> MagickGetImageIndexHolder.MH;
            case "MagickGetImageInterlaceScheme" -> MagickGetImageInterlaceSchemeHolder.MH;
            case "MagickGetImageIterations" -> MagickGetImageIterationsHolder.MH;
            case "MagickGetImageMatte" -> MagickGetImageMatteHolder.MH;
            case "MagickGetImageMatteColor" -> MagickGetImageMatteColorHolder.MH;
            case "MagickGetImageOrientation" -> MagickGetImageOrientationHolder.MH;
            case "MagickGetImagePage" -> MagickGetImagePageHolder.MH;
            case "MagickGetImagePixels" -> MagickGetImagePixelsHolder.MH;
            case "MagickGetImageProfile" -> MagickGetImageProfileHolder.MH;
            case "MagickGetImageRedPrimary" -> MagickGetImageRedPrimaryHolder.MH;
            case "MagickGetImageRenderingIntent" -> MagickGetImageRenderingIntentHolder.MH;
            case "MagickGetImageResolution" -> MagickGetImageResolutionHolder.MH;
            case "MagickGetImageSavedType" -> MagickGetImageSavedTypeHolder.MH;
            case "MagickGetImageScene" -> MagickGetImageSceneHolder.MH;
            case "MagickGetImageSignature" -> MagickGetImageSignatureHolder.MH;
            case "MagickGetImageSize" -> MagickGetImageSizeHolder.MH;
            case "MagickGetImageType" -> MagickGetImageTypeHolder.MH;
            case "MagickGetImageUnits" -> MagickGetImageUnitsHolder.MH;
            case "MagickGetImageVirtualPixelMethod" -> MagickGetImageVirtualPixelMethodHolder.MH;
            case "MagickGetImageWhitePoint" -> MagickGetImageWhitePointHolder.MH;
            default -> null;
        };
    }

    static @Nullable MethodHandle resolvePart1(String cName) {
        return switch (cName) {
            case "MagickGetImageWidth" -> MagickGetImageWidthHolder.MH;
            case "MagickGetNumberImages" -> MagickGetNumberImagesHolder.MH;
            case "MagickGetPackageName" -> MagickGetPackageNameHolder.MH;
            case "MagickGetQuantumDepth" -> MagickGetQuantumDepthHolder.MH;
            case "MagickGetReleaseDate" -> MagickGetReleaseDateHolder.MH;
            case "MagickGetResourceLimit" -> MagickGetResourceLimitHolder.MH;
            case "MagickGetSamplingFactors" -> MagickGetSamplingFactorsHolder.MH;
            case "MagickGetSize" -> MagickGetSizeHolder.MH;
            case "MagickGetVersion" -> MagickGetVersionHolder.MH;
            case "MagickHaldClutImage" -> MagickHaldClutImageHolder.MH;
            case "MagickHasColormap" -> MagickHasColormapHolder.MH;
            case "MagickHasNextImage" -> MagickHasNextImageHolder.MH;
            case "MagickHasPreviousImage" -> MagickHasPreviousImageHolder.MH;
            case "MagickImplodeImage" -> MagickImplodeImageHolder.MH;
            case "MagickIsGrayImage" -> MagickIsGrayImageHolder.MH;
            case "MagickIsMonochromeImage" -> MagickIsMonochromeImageHolder.MH;
            case "MagickIsOpaqueImage" -> MagickIsOpaqueImageHolder.MH;
            case "MagickIsPaletteImage" -> MagickIsPaletteImageHolder.MH;
            case "MagickLabelImage" -> MagickLabelImageHolder.MH;
            case "MagickLevelImage" -> MagickLevelImageHolder.MH;
            case "MagickLevelImageChannel" -> MagickLevelImageChannelHolder.MH;
            case "MagickMagnifyImage" -> MagickMagnifyImageHolder.MH;
            case "MagickMapImage" -> MagickMapImageHolder.MH;
            case "MagickMedianFilterImage" -> MagickMedianFilterImageHolder.MH;
            case "MagickMinifyImage" -> MagickMinifyImageHolder.MH;
            case "MagickModulateImage" -> MagickModulateImageHolder.MH;
            case "MagickMontageImage" -> MagickMontageImageHolder.MH;
            case "MagickMorphImages" -> MagickMorphImagesHolder.MH;
            case "MagickMosaicImages" -> MagickMosaicImagesHolder.MH;
            case "MagickMotionBlurImage" -> MagickMotionBlurImageHolder.MH;
            case "MagickNegateImage" -> MagickNegateImageHolder.MH;
            case "MagickNegateImageChannel" -> MagickNegateImageChannelHolder.MH;
            case "MagickNextImage" -> MagickNextImageHolder.MH;
            case "MagickNormalizeImage" -> MagickNormalizeImageHolder.MH;
            case "MagickOilPaintImage" -> MagickOilPaintImageHolder.MH;
            case "MagickOpaqueImage" -> MagickOpaqueImageHolder.MH;
            case "MagickOperatorImageChannel" -> MagickOperatorImageChannelHolder.MH;
            case "MagickPingImage" -> MagickPingImageHolder.MH;
            case "MagickPreviewImages" -> MagickPreviewImagesHolder.MH;
            case "MagickPreviousImage" -> MagickPreviousImageHolder.MH;
            case "MagickProfileImage" -> MagickProfileImageHolder.MH;
            case "MagickQuantizeImage" -> MagickQuantizeImageHolder.MH;
            case "MagickQuantizeImages" -> MagickQuantizeImagesHolder.MH;
            case "MagickQueryFontMetrics" -> MagickQueryFontMetricsHolder.MH;
            case "MagickQueryFonts" -> MagickQueryFontsHolder.MH;
            case "MagickQueryFormats" -> MagickQueryFormatsHolder.MH;
            case "MagickRadialBlurImage" -> MagickRadialBlurImageHolder.MH;
            case "MagickRaiseImage" -> MagickRaiseImageHolder.MH;
            case "MagickReadImage" -> MagickReadImageHolder.MH;
            case "MagickReadImageBlob" -> MagickReadImageBlobHolder.MH;
            case "MagickReduceNoiseImage" -> MagickReduceNoiseImageHolder.MH;
            case "MagickRelinquishMemory" -> MagickRelinquishMemoryHolder.MH;
            case "MagickRemoveImage" -> MagickRemoveImageHolder.MH;
            case "MagickRemoveImageOption" -> MagickRemoveImageOptionHolder.MH;
            case "MagickRemoveImageProfile" -> MagickRemoveImageProfileHolder.MH;
            case "MagickResampleImage" -> MagickResampleImageHolder.MH;
            case "MagickResetIterator" -> MagickResetIteratorHolder.MH;
            case "MagickResizeImage" -> MagickResizeImageHolder.MH;
            case "MagickRollImage" -> MagickRollImageHolder.MH;
            case "MagickRotateImage" -> MagickRotateImageHolder.MH;
            case "MagickSampleImage" -> MagickSampleImageHolder.MH;
            case "MagickScaleImage" -> MagickScaleImageHolder.MH;
            case "MagickSeparateImageChannel" -> MagickSeparateImageChannelHolder.MH;
            case "MagickSetBackgroundColor" -> MagickSetBackgroundColorHolder.MH;
            case "MagickSetCompressionQuality" -> MagickSetCompressionQualityHolder.MH;
            case "MagickSetDepth" -> MagickSetDepthHolder.MH;
            case "MagickSetFilename" -> MagickSetFilenameHolder.MH;
            case "MagickSetFormat" -> MagickSetFormatHolder.MH;
            case "MagickSetImage" -> MagickSetImageHolder.MH;
            case "MagickSetImageAttribute" -> MagickSetImageAttributeHolder.MH;
            case "MagickSetImageBackgroundColor" -> MagickSetImageBackgroundColorHolder.MH;
            case "MagickSetImageBluePrimary" -> MagickSetImageBluePrimaryHolder.MH;
            case "MagickSetImageBorderColor" -> MagickSetImageBorderColorHolder.MH;
            case "MagickSetImageChannelDepth" -> MagickSetImageChannelDepthHolder.MH;
            case "MagickSetImageColormapColor" -> MagickSetImageColormapColorHolder.MH;
            case "MagickSetImageColorspace" -> MagickSetImageColorspaceHolder.MH;
            case "MagickSetImageCompose" -> MagickSetImageComposeHolder.MH;
            case "MagickSetImageCompression" -> MagickSetImageCompressionHolder.MH;
            case "MagickSetImageDelay" -> MagickSetImageDelayHolder.MH;
            case "MagickSetImageDepth" -> MagickSetImageDepthHolder.MH;
            case "MagickSetImageDispose" -> MagickSetImageDisposeHolder.MH;
            case "MagickSetImageFilename" -> MagickSetImageFilenameHolder.MH;
            case "MagickSetImageFormat" -> MagickSetImageFormatHolder.MH;
            case "MagickSetImageFuzz" -> MagickSetImageFuzzHolder.MH;
            case "MagickSetImageGamma" -> MagickSetImageGammaHolder.MH;
            case "MagickSetImageGeometry" -> MagickSetImageGeometryHolder.MH;
            case "MagickSetImageGravity" -> MagickSetImageGravityHolder.MH;
            case "MagickSetImageGreenPrimary" -> MagickSetImageGreenPrimaryHolder.MH;
            case "MagickSetImageIndex" -> MagickSetImageIndexHolder.MH;
            case "MagickSetImageInterlaceScheme" -> MagickSetImageInterlaceSchemeHolder.MH;
            case "MagickSetImageIterations" -> MagickSetImageIterationsHolder.MH;
            case "MagickSetImageMatte" -> MagickSetImageMatteHolder.MH;
            case "MagickSetImageMatteColor" -> MagickSetImageMatteColorHolder.MH;
            case "MagickSetImageOption" -> MagickSetImageOptionHolder.MH;
            case "MagickSetImageOrientation" -> MagickSetImageOrientationHolder.MH;
            case "MagickSetImagePage" -> MagickSetImagePageHolder.MH;
            case "MagickSetImagePixels" -> MagickSetImagePixelsHolder.MH;
            case "MagickSetImageProfile" -> MagickSetImageProfileHolder.MH;
            case "MagickSetImageRedPrimary" -> MagickSetImageRedPrimaryHolder.MH;
            case "MagickSetImageRenderingIntent" -> MagickSetImageRenderingIntentHolder.MH;
            default -> null;
        };
    }

    static @Nullable MethodHandle resolvePart2(String cName) {
        return switch (cName) {
            case "MagickSetImageResolution" -> MagickSetImageResolutionHolder.MH;
            case "MagickSetImageSavedType" -> MagickSetImageSavedTypeHolder.MH;
            case "MagickSetImageScene" -> MagickSetImageSceneHolder.MH;
            case "MagickSetImageType" -> MagickSetImageTypeHolder.MH;
            case "MagickSetImageUnits" -> MagickSetImageUnitsHolder.MH;
            case "MagickSetImageVirtualPixelMethod" -> MagickSetImageVirtualPixelMethodHolder.MH;
            case "MagickSetImageWhitePoint" -> MagickSetImageWhitePointHolder.MH;
            case "MagickSetInterlaceScheme" -> MagickSetInterlaceSchemeHolder.MH;
            case "MagickSetPassphrase" -> MagickSetPassphraseHolder.MH;
            case "MagickSetResolution" -> MagickSetResolutionHolder.MH;
            case "MagickSetResolutionUnits" -> MagickSetResolutionUnitsHolder.MH;
            case "MagickSetResourceLimit" -> MagickSetResourceLimitHolder.MH;
            case "MagickSetSamplingFactors" -> MagickSetSamplingFactorsHolder.MH;
            case "MagickSetSize" -> MagickSetSizeHolder.MH;
            case "MagickSharpenImage" -> MagickSharpenImageHolder.MH;
            case "MagickShaveImage" -> MagickShaveImageHolder.MH;
            case "MagickShearImage" -> MagickShearImageHolder.MH;
            case "MagickSolarizeImage" -> MagickSolarizeImageHolder.MH;
            case "MagickSpreadImage" -> MagickSpreadImageHolder.MH;
            case "MagickSteganoImage" -> MagickSteganoImageHolder.MH;
            case "MagickStereoImage" -> MagickStereoImageHolder.MH;
            case "MagickStripImage" -> MagickStripImageHolder.MH;
            case "MagickSwirlImage" -> MagickSwirlImageHolder.MH;
            case "MagickTextureImage" -> MagickTextureImageHolder.MH;
            case "MagickThresholdImage" -> MagickThresholdImageHolder.MH;
            case "MagickThresholdImageChannel" -> MagickThresholdImageChannelHolder.MH;
            case "MagickTintImage" -> MagickTintImageHolder.MH;
            case "MagickTransformImage" -> MagickTransformImageHolder.MH;
            case "MagickTrimImage" -> MagickTrimImageHolder.MH;
            case "MagickUnsharpMaskImage" -> MagickUnsharpMaskImageHolder.MH;
            case "MagickWaveImage" -> MagickWaveImageHolder.MH;
            case "MagickWhiteThresholdImage" -> MagickWhiteThresholdImageHolder.MH;
            case "MagickWriteImage" -> MagickWriteImageHolder.MH;
            case "MagickWriteImageBlob" -> MagickWriteImageBlobHolder.MH;
            case "MagickWriteImages" -> MagickWriteImagesHolder.MH;
            case "NewMagickWand" -> NewMagickWandHolder.MH;
            default -> null;
        };
    }
    static final class CloneMagickWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "CloneMagickWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class CopyMagickStringHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "CopyMagickString",
                FunctionDescriptor.of(
                        NativeBindings.C_SIZE_T,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_SIZE_T));
    }
    static final class DestroyMagickWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "DestroyMagickWand",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickAdaptiveThresholdImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAdaptiveThresholdImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickAddImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAddImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickAddNoiseImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAddNoiseImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickAffineTransformImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAffineTransformImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickAnnotateImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAnnotateImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.ADDRESS));
    }
    static final class MagickAppendImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAppendImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickAutoOrientImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAutoOrientImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickAverageImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickAverageImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickBlackThresholdImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickBlackThresholdImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickBlurImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickBlurImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickBorderImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickBorderImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG));
    }
    static final class MagickCdlImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCdlImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickCharcoalImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCharcoalImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickChopImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickChopImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickClearExceptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickClearException",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickClipImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickClipImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickClipPathImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickClipPathImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickCoalesceImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCoalesceImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickColorFloodfillImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickColorFloodfillImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickColorizeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickColorizeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickCommentImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCommentImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickCompareImageChannelsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCompareImageChannels",
                FunctionDescriptor.of(
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
    }
    static final class MagickCompareImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCompareImages",
                FunctionDescriptor.of(
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
    }
    static final class MagickCompositeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCompositeImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickContrastImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickContrastImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickConvolveImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickConvolveImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        ValueLayout.ADDRESS));
    }
    static final class MagickCropImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCropImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickCycleColormapImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickCycleColormapImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_LONG));
    }
    static final class MagickDeconstructImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDeconstructImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDescribeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDescribeImage",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickDespeckleImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDespeckleImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickDrawImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickDrawImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickEdgeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickEdgeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickEmbossImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickEmbossImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickEnhanceImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickEnhanceImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickEqualizeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickEqualizeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickExtentImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickExtentImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_SIZE_T,
                        NativeBindings.C_SIZE_T,
                        NativeBindings.C_SIZE_T,
                        NativeBindings.C_SIZE_T));
    }
    static final class MagickFlattenImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickFlattenImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickFlipImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickFlipImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickFlopImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickFlopImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickFrameImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickFrameImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickFxImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickFxImage",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickFxImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickFxImageChannel",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGammaImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGammaImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickGammaImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGammaImageChannel",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickGetConfigureInfoHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetConfigureInfo",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetCopyrightHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetCopyright",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
    static final class MagickGetExceptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetException",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetFilenameHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetFilename",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetHomeURLHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetHomeURL",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
    static final class MagickGetImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImage",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageAttributeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageAttribute",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageBackgroundColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageBackgroundColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageBluePrimaryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageBluePrimary",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageBorderColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageBorderColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageBoundingBoxHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageBoundingBox",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS));
    }
    static final class MagickGetImageChannelDepthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageChannelDepth",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickGetImageChannelExtremaHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageChannelExtrema",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS));
    }
    static final class MagickGetImageChannelMeanHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageChannelMean",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS));
    }
    static final class MagickGetImageColormapColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageColormapColor",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        ValueLayout.ADDRESS));
    }
    static final class MagickGetImageColorsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageColors",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageColorspaceHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageColorspace",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageComposeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageCompose",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageCompressionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageCompression",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageDelayHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageDelay",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageDepthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageDepth",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageDisposeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageDispose",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageExtremaHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageExtrema",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageFilenameHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageFilename",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageFormatHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageFormat",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageFuzzHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageFuzz",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageGammaHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageGamma",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageGeometryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageGeometry",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageGravityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageGravity",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageGreenPrimaryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageGreenPrimary",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageHeightHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageHeight",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageHistogramHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageHistogram",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageIndexHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageIndex",
                FunctionDescriptor.of(NativeBindings.C_LONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageInterlaceSchemeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageInterlaceScheme",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageIterationsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageIterations",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageMatteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageMatte",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageMatteColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageMatteColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageOrientationHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageOrientation",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImagePageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImagePage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS));
    }
    static final class MagickGetImagePixelsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImagePixels",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
    }
    static final class MagickGetImageProfileHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageProfile",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageRedPrimaryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageRedPrimary",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageRenderingIntentHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageRenderingIntent",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageResolutionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageResolution",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageSavedTypeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageSavedType",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageSceneHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageScene",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageSignatureHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageSignature",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageSizeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageSize",
                FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageTypeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageType",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageUnitsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageUnits",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageVirtualPixelMethodHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageVirtualPixelMethod",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageWhitePointHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageWhitePoint",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetImageWidthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetImageWidth",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetNumberImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetNumberImages",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class MagickGetPackageNameHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetPackageName",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
    static final class MagickGetQuantumDepthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetQuantumDepth",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetReleaseDateHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetReleaseDate",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
    static final class MagickGetResourceLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetResourceLimit",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.JAVA_INT));
    }
    static final class MagickGetSamplingFactorsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetSamplingFactors",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetSizeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetSize",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickGetVersionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickGetVersion",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickHaldClutImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickHaldClutImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickHasColormapHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickHasColormap",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickHasNextImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickHasNextImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickHasPreviousImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickHasPreviousImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickImplodeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickImplodeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickIsGrayImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickIsGrayImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickIsMonochromeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickIsMonochromeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickIsOpaqueImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickIsOpaqueImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickIsPaletteImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickIsPaletteImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickLabelImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickLabelImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickLevelImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickLevelImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickLevelImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickLevelImageChannel",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickMagnifyImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMagnifyImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickMapImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMapImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickMedianFilterImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMedianFilterImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickMinifyImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMinifyImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickModulateImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickModulateImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickMontageImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMontageImage",
                FunctionDescriptor.of(
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
    }
    static final class MagickMorphImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMorphImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickMosaicImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMosaicImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickMotionBlurImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickMotionBlurImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickNegateImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickNegateImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickNegateImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickNegateImageChannel",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickNextImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickNextImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickNormalizeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickNormalizeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickOilPaintImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickOilPaintImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickOpaqueImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickOpaqueImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickOperatorImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickOperatorImageChannel",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickPingImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickPingImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickPreviewImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickPreviewImages",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickPreviousImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickPreviousImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickProfileImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickProfileImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG));
    }
    static final class MagickQuantizeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickQuantizeImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        ValueLayout.JAVA_INT,
                        NativeBindings.C_ULONG,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickQuantizeImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickQuantizeImages",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        ValueLayout.JAVA_INT,
                        NativeBindings.C_ULONG,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickQueryFontMetricsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickQueryFontMetrics",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickQueryFontsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickQueryFonts",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickQueryFormatsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickQueryFormats",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickRadialBlurImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRadialBlurImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickRaiseImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRaiseImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG,
                        ValueLayout.JAVA_INT));
    }
    static final class MagickReadImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickReadImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickReadImageBlobHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickReadImageBlob",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_SIZE_T));
    }
    static final class MagickReduceNoiseImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickReduceNoiseImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickRelinquishMemoryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRelinquishMemory",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickRemoveImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRemoveImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickRemoveImageOptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRemoveImageOption",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickRemoveImageProfileHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRemoveImageProfile",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickResampleImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickResampleImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickResetIteratorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickResetIterator",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class MagickResizeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickResizeImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickRollImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRollImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickRotateImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickRotateImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSampleImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSampleImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG));
    }
    static final class MagickScaleImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickScaleImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG));
    }
    static final class MagickSeparateImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSeparateImageChannel",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetBackgroundColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetBackgroundColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetCompressionQualityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetCompressionQuality",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickSetDepthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetDepth",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_SIZE_T));
    }
    static final class MagickSetFilenameHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetFilename",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetFormatHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetFormat",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageAttributeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageAttribute",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageBackgroundColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageBackgroundColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageBluePrimaryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageBluePrimary",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetImageBorderColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageBorderColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageChannelDepthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageChannelDepth",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        NativeBindings.C_ULONG));
    }
    static final class MagickSetImageColormapColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageColormapColor",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        ValueLayout.ADDRESS));
    }
    static final class MagickSetImageColorspaceHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageColorspace",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageComposeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageCompose",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageCompressionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageCompression",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageDelayHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageDelay",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickSetImageDepthHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageDepth",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickSetImageDisposeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageDispose",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageFilenameHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageFilename",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageFormatHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageFormat",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageFuzzHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageFuzz",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetImageGammaHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageGamma",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetImageGeometryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageGeometry",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageGravityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageGravity",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageGreenPrimaryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageGreenPrimary",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetImageIndexHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageIndex",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_LONG));
    }
    static final class MagickSetImageInterlaceSchemeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageInterlaceScheme",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageIterationsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageIterations",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickSetImageMatteHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageMatte",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageMatteColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageMatteColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetImageOptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageOption",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS));
    }
    static final class MagickSetImageOrientationHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageOrientation",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImagePageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImagePage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG));
    }
    static final class MagickSetImagePixelsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImagePixels",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_LONG,
                        NativeBindings.C_LONG,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
    }
    static final class MagickSetImageProfileHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageProfile",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG));
    }
    static final class MagickSetImageRedPrimaryHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageRedPrimary",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetImageRenderingIntentHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageRenderingIntent",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageResolutionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageResolution",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetImageSavedTypeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageSavedType",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageSceneHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageScene",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class MagickSetImageTypeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageType",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageUnitsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageUnits",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageVirtualPixelMethodHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageVirtualPixelMethod",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetImageWhitePointHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetImageWhitePoint",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetInterlaceSchemeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetInterlaceScheme",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetPassphraseHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetPassphrase",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickSetResolutionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetResolution",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSetResolutionUnitsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetResolutionUnits",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }
    static final class MagickSetResourceLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetResourceLimit",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, NativeBindings.C_ULONG));
    }
    static final class MagickSetSamplingFactorsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetSamplingFactors",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        ValueLayout.ADDRESS));
    }
    static final class MagickSetSizeHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSetSize",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG));
    }
    static final class MagickSharpenImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSharpenImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickShaveImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickShaveImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_ULONG,
                        NativeBindings.C_ULONG));
    }
    static final class MagickShearImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickShearImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSolarizeImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSolarizeImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSpreadImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSpreadImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickSteganoImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSteganoImage",
                FunctionDescriptor.of(
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_LONG));
    }
    static final class MagickStereoImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickStereoImage",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickStripImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickStripImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }
    static final class MagickSwirlImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickSwirlImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickTextureImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickTextureImage",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickThresholdImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickThresholdImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickThresholdImageChannelHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickThresholdImageChannel",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickTintImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickTintImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickTransformImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickTransformImage",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickTrimImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickTrimImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickUnsharpMaskImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickUnsharpMaskImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickWaveImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickWaveImage",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_DOUBLE,
                        ValueLayout.JAVA_DOUBLE));
    }
    static final class MagickWhiteThresholdImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickWhiteThresholdImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickWriteImageHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickWriteImage",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickWriteImageBlobHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickWriteImageBlob",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class MagickWriteImagesHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "MagickWriteImages",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT));
    }
    static final class NewMagickWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "NewMagickWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
}
