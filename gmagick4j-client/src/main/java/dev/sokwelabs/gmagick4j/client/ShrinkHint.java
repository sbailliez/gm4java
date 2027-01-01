/*
 * Copyright (c) 2026 the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.client;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calculates the {@code -size} hint that makes the JPEG decoder reduce the image. The decoded image has at least 2
 * times the size that each resize operation needs, so the resize filter has sufficient pixels.
 */
final class ShrinkHint {
    private static final int MULTIPLIER = 2;
    private static final String AUTO_ORIENT = "-auto-orient";
    private static final Set<String> RESIZE = Set.of("-resize", "-thumbnail");
    /** Operations that give the same result before and after the decoder reduces the image. */
    private static final Set<String> SAFE_FLAGS = Set.of(AUTO_ORIENT, "-strip", "+dither", "-coalesce");
    private static final Set<String> SAFE_OPTIONS = Set.of(
            "+profile", "-quality", "-background", "-gravity", "-bordercolor", "-fuzz", "-colorspace", "-interlace",
            "-define", "-transparent", "-colors", "-filter");
    /**
     * A resize to a size in pixels. {@code %}, {@code <}, and {@code @} use the size of the input, and so do
     * {@code !} and {@code ^} if one dimension is absent.
     */
    private static final Pattern GEOMETRY = Pattern.compile("(\\d{1,9})x(\\d{1,9})[>!^]*|(\\d{1,9})x>?|x(\\d{1,9})>?");
    private static final int BOTH_WIDTH = 1;
    private static final int BOTH_HEIGHT = 2;
    private static final int ONLY_WIDTH = 3;
    private static final int ONLY_HEIGHT = 4;

    private final List<Target> targets;
    private final boolean rotates;

    /** The size of a resize operation. A dimension that is absent is 0. */
    private record Target(int width, int height) {
    }

    private ShrinkHint(List<Target> targets, boolean rotates) {
        this.targets = targets;
        this.rotates = rotates;
    }

    /**
     * Examines the operations of a command.
     *
     * @return empty if there is no resize to a size in pixels, or if an operation before it uses the size or the
     *         positions of the pixels, or writes the image
     */
    static Optional<ShrinkHint> of(List<String> operations) {
        List<Target> targets = new ArrayList<>();
        for (int i = 0; i < operations.size(); i++) {
            String operation = operations.get(i);
            if (RESIZE.contains(operation) && i + 1 < operations.size()) {
                i++;
                Target target = parse(operations.get(i));
                if (target != null) {
                    targets.add(target);
                } else if (targets.isEmpty()) {
                    return Optional.empty();
                }
            } else if (targets.isEmpty()) {
                if (SAFE_OPTIONS.contains(operation)) {
                    i++;
                } else if (!SAFE_FLAGS.contains(operation)) {
                    return Optional.empty();
                }
            }
        }
        return targets.isEmpty()
                ? Optional.empty()
                : Optional.of(new ShrinkHint(List.copyOf(targets), operations.contains(AUTO_ORIENT)));
    }

    private static @Nullable Target parse(String geometry) {
        Matcher matcher = GEOMETRY.matcher(geometry);
        if (!matcher.matches()) {
            return null;
        }
        return matcher.group(BOTH_WIDTH) != null
                ? new Target(size(matcher, BOTH_WIDTH), size(matcher, BOTH_HEIGHT))
                : new Target(size(matcher, ONLY_WIDTH), size(matcher, ONLY_HEIGHT));
    }

    private static int size(Matcher matcher, int group) {
        String digits = matcher.group(group);
        return digits == null ? 0 : Integer.parseInt(digits);
    }

    /**
     * Calculates the hint for an image. Both dimensions are necessary, because GraphicsMagick ignores a hint with one.
     *
     * @return the {@code WxH} argument, or empty if the decoder must not reduce the image. With a hint that is larger
     *         than the image, the decoder would enlarge it
     */
    Optional<String> argument(JpegSize image) {
        if (image.width() <= 0 || image.height() <= 0) {
            return Optional.empty();
        }
        Scale scale = new Scale(0, 1);
        for (Target target : targets) {
            scale = scale.max(target.width(), image.width()).max(target.height(), image.height());
            if (rotates) {
                // The EXIF orientation can exchange the width and the height
                scale = scale.max(target.width(), image.height()).max(target.height(), image.width());
            }
        }
        long numerator = scale.numerator() * MULTIPLIER;
        if (numerator <= 0 || numerator >= scale.denominator()) {
            return Optional.empty();
        }
        return Optional.of(Math.ceilDiv(image.width() * numerator, scale.denominator())
                + "x" + Math.ceilDiv(image.height() * numerator, scale.denominator()));
    }

    /** A fraction, because a rounding error would make the decoder use the next larger size. */
    private record Scale(long numerator, long denominator) {
        Scale max(long otherNumerator, long otherDenominator) {
            return otherNumerator * denominator > numerator * otherDenominator
                    ? new Scale(otherNumerator, otherDenominator)
                    : this;
        }
    }
}
