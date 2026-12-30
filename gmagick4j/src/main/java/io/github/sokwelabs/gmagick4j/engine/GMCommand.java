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
package io.github.sokwelabs.gmagick4j.engine;

import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Zero-dependency fluent builder for GraphicsMagick batch commands.
 * <p>
 * Instances are mutable and not thread safe; create a fresh builder per command.
 * <p>
 * Example:
 * <pre>{@code
 * GMCommand.convert()
 *     .sizeHint(300, 300)
 *     .inputFirstFrame(sourcePath)
 *     .resize(300, 300)
 *     .stripProfiles()
 *     .quality(85)
 *     .output(targetPath)
 *     .execute(gmService);
 * }</pre>
 */
public final class GMCommand {
    private static final double MIN_QUALITY = 0.0;
    private static final double MAX_QUALITY = 100.0;
    private static final double MAX_PERCENT = 100.0;

    private final List<String> args = new ArrayList<>();
    private @Nullable Duration timeout;

    private GMCommand(String subcommand) {
        args.add(requireNonBlank(subcommand, "subcommand"));
    }

    /**
     * Creates a new {@code convert} command builder.
     *
     * @return a new command builder
     */
    public static GMCommand convert() {
        return new GMCommand("convert");
    }

    /**
     * Creates a new {@code identify} command builder.
     *
     * @return a new command builder
     */
    public static GMCommand identify() {
        return new GMCommand("identify");
    }

    /**
     * Creates a new {@code composite} command builder.
     *
     * @return a new command builder
     */
    public static GMCommand composite() {
        return new GMCommand("composite");
    }

    /**
     * Creates a new {@code mogrify} command builder.
     *
     * @return a new command builder
     */
    public static GMCommand mogrify() {
        return new GMCommand("mogrify");
    }

    /**
     * Creates a new command builder for an arbitrary GraphicsMagick subcommand.
     *
     * @param subcommand
     *            the subcommand name (for example {@code "convert"} or {@code "identify"})
     * @return a new command builder
     */
    public static GMCommand of(String subcommand) {
        return new GMCommand(subcommand);
    }

    /**
     * Appends a single raw argument.
     *
     * @param argument
     *            the argument to append
     * @return this builder
     */
    public GMCommand arg(String argument) {
        args.add(Objects.requireNonNull(argument, "argument"));
        return this;
    }

    /**
     * Appends multiple raw arguments.
     *
     * @param arguments
     *            the arguments to append
     * @return this builder
     */
    public GMCommand args(String... arguments) {
        Objects.requireNonNull(arguments, "arguments");
        for (String argument : arguments) {
            args.add(Objects.requireNonNull(argument, "arguments element"));
        }
        return this;
    }

    /**
     * Appends a single flag option (such as {@code "-ping"}).
     *
     * @param flag
     *            the flag to append (must not be blank)
     * @return this builder
     */
    public GMCommand flag(String flag) {
        args.add(requireNonBlank(flag, "flag"));
        return this;
    }

    /**
     * Appends an option and its value (such as {@code "-format"}, {@code "%w %h"}).
     *
     * @param option
     *            the option name (must not be blank)
     * @param value
     *            the option value (may be empty, must not be null)
     * @return this builder
     */
    public GMCommand option(String option, String value) {
        args.add(requireNonBlank(option, "option"));
        args.add(Objects.requireNonNull(value, "value"));
        return this;
    }

    /**
     * Appends an input image path.
     *
     * @param path
     *            input image path
     * @return this builder
     */
    public GMCommand input(Path path) {
        return arg(Objects.requireNonNull(path, "path").toString());
    }

    /**
     * Appends an input image file.
     *
     * @param file
     *            input image file
     * @return this builder
     */
    public GMCommand input(File file) {
        return arg(Objects.requireNonNull(file, "file").getPath());
    }

    /**
     * Appends the first frame ({@code [0]}) of an input image path, avoiding decoding extra frames in multi-frame
     * formats such as GIF, animated WebP, TIFF, or PDF.
     *
     * @param path
     *            input image path
     * @return this builder
     */
    public GMCommand inputFirstFrame(Path path) {
        return inputFrame(path, 0);
    }

    /**
     * Appends the first frame ({@code [0]}) of an input image file, avoiding decoding extra frames in multi-frame
     * formats such as GIF, animated WebP, TIFF, or PDF.
     *
     * @param file
     *            input image file
     * @return this builder
     */
    public GMCommand inputFirstFrame(File file) {
        return inputFrame(file, 0);
    }

    /**
     * Appends a specific frame ({@code [frameIndex]}) of an input image path.
     *
     * @param path
     *            input image path
     * @param frameIndex
     *            zero-based frame index
     * @return this builder
     */
    public GMCommand inputFrame(Path path, int frameIndex) {
        return inputFrame(Objects.requireNonNull(path, "path").toString(), frameIndex);
    }

    /**
     * Appends a specific frame ({@code [frameIndex]}) of an input image file.
     *
     * @param file
     *            input image file
     * @param frameIndex
     *            zero-based frame index
     * @return this builder
     */
    public GMCommand inputFrame(File file, int frameIndex) {
        return inputFrame(Objects.requireNonNull(file, "file").getPath(), frameIndex);
    }

    private GMCommand inputFrame(String pathString, int frameIndex) {
        if (frameIndex < 0) {
            throw new IllegalArgumentException("frameIndex must not be negative");
        }
        return arg(pathString + "[" + frameIndex + "]");
    }

    /**
     * Appends {@code -size <width>x<height>}. Place before {@link #input(Path)} / {@link #input(File)} to enable
     * JPEG shrink-on-load during decode.
     *
     * @param width
     *            size hint width in pixels (must be positive)
     * @param height
     *            size hint height in pixels (must be positive)
     * @return this builder
     */
    public GMCommand sizeHint(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width and height must be positive");
        }
        return option("-size", width + "x" + height);
    }

    /**
     * Appends an input image path with an explicit GraphicsMagick format prefix (for example {@code png:/path/file}).
     * <p>
     * Prefer this overload for untrusted paths so GraphicsMagick cannot interpret protocol prefixes or leading flags.
     *
     * @param format
     *            the image format prefix (must not be blank, contain {@code ':'}, or contain whitespace)
     * @param path
     *            input image path
     * @return this builder
     */
    public GMCommand input(String format, Path path) {
        return arg(prefixedPath(format, Objects.requireNonNull(path, "path").toString()));
    }

    /**
     * Appends an input image file with an explicit GraphicsMagick format prefix (for example {@code png:/path/file}).
     *
     * @param format
     *            the image format prefix (must not be blank, contain {@code ':'}, or contain whitespace)
     * @param file
     *            input image file
     * @return this builder
     */
    public GMCommand input(String format, File file) {
        return arg(prefixedPath(format, Objects.requireNonNull(file, "file").getPath()));
    }

    /**
     * Appends an output image path.
     *
     * @param path
     *            output image path
     * @return this builder
     */
    public GMCommand output(Path path) {
        return arg(Objects.requireNonNull(path, "path").toString());
    }

    /**
     * Appends an output image file.
     *
     * @param file
     *            output image file
     * @return this builder
     */
    public GMCommand output(File file) {
        return arg(Objects.requireNonNull(file, "file").getPath());
    }

    /**
     * Appends an output image path with an explicit GraphicsMagick format prefix (for example {@code png:/path/file}).
     *
     * @param format
     *            the output format prefix (must not be blank, contain {@code ':'}, or contain whitespace)
     * @param path
     *            output image path
     * @return this builder
     */
    public GMCommand output(String format, Path path) {
        return arg(prefixedPath(format, Objects.requireNonNull(path, "path").toString()));
    }

    /**
     * Appends an output image file with an explicit GraphicsMagick format prefix (for example {@code png:/path/file}).
     *
     * @param format
     *            the output format prefix (must not be blank, contain {@code ':'}, or contain whitespace)
     * @param file
     *            output image file
     * @return this builder
     */
    public GMCommand output(String format, File file) {
        return arg(prefixedPath(format, Objects.requireNonNull(file, "file").getPath()));
    }

    /**
     * Appends {@code info:-} so {@code convert} writes formatted metadata (for example from {@link #format(String)})
     * to stdout instead of writing an image file.
     *
     * @return this builder
     */
    public GMCommand outputInfo() {
        return arg("info:-");
    }

    /**
     * Appends {@code -ping}.
     *
     * @return this builder
     */
    public GMCommand ping() {
        return flag("-ping");
    }

    /**
     * Appends {@code -format <format>}.
     *
     * @param format
     *            the GraphicsMagick format string
     * @return this builder
     */
    public GMCommand format(String format) {
        return option("-format", format);
    }

    /**
     * Appends {@code -resize <width>x<height>}.
     *
     * @param width
     *            target width in pixels (must be positive)
     * @param height
     *            target height in pixels (must be positive)
     * @return this builder
     */
    public GMCommand resize(int width, int height) {
        return resize(width, height, "");
    }

    /**
     * Appends {@code -resize <width>x<height><modifier>} (for example modifier {@code ">"} or {@code "^"}).
     *
     * @param width
     *            target width in pixels (must be positive)
     * @param height
     *            target height in pixels (must be positive)
     * @param modifier
     *            GraphicsMagick geometry modifier (may be empty, must not be null)
     * @return this builder
     */
    public GMCommand resize(int width, int height, String modifier) {
        requirePositiveDimensions(width, height);
        Objects.requireNonNull(modifier, "modifier");
        return option("-resize", width + "x" + height + modifier);
    }

    /**
     * Appends {@code -resize <width>x}, preserving aspect ratio.
     *
     * @param width
     *            target width in pixels (must be positive)
     * @return this builder
     */
    public GMCommand resizeWidth(int width) {
        if (width <= 0) {
            throw new IllegalArgumentException("width must be positive");
        }
        return option("-resize", width + "x");
    }

    /**
     * Appends {@code -resize x<height>}, preserving aspect ratio.
     *
     * @param height
     *            target height in pixels (must be positive)
     * @return this builder
     */
    public GMCommand resizeHeight(int height) {
        if (height <= 0) {
            throw new IllegalArgumentException("height must be positive");
        }
        return option("-resize", "x" + height);
    }

    /**
     * Appends {@code -resize <geometry>}.
     *
     * @param geometry
     *            the GraphicsMagick geometry specification (for example {@code "300x300>"})
     * @return this builder
     */
    public GMCommand resize(String geometry) {
        return option("-resize", requireNonBlank(geometry, "geometry"));
    }

    /**
     * Appends {@code -thumbnail <width>x<height>}.
     *
     * @param width
     *            target width in pixels (must be positive)
     * @param height
     *            target height in pixels (must be positive)
     * @return this builder
     */
    public GMCommand thumbnail(int width, int height) {
        requirePositiveDimensions(width, height);
        return option("-thumbnail", width + "x" + height);
    }

    /**
     * Appends {@code -auto-orient}.
     *
     * @return this builder
     */
    public GMCommand autoOrient() {
        return flag("-auto-orient");
    }

    /**
     * Appends {@code -strip}.
     *
     * @return this builder
     */
    public GMCommand strip() {
        return flag("-strip");
    }

    /**
     * Appends {@code -crop <width>x<height><+x|-x><+y|-y>}.
     *
     * @param width
     *            crop width in pixels (must be positive)
     * @param height
     *            crop height in pixels (must be positive)
     * @param x
     *            horizontal offset in pixels
     * @param y
     *            vertical offset in pixels
     * @return this builder
     */
    public GMCommand crop(int width, int height, int x, int y) {
        requirePositiveDimensions(width, height);
        return option("-crop", width + "x" + height + signedOffset(x) + signedOffset(y));
    }

    /**
     * Appends {@code -background <color>}.
     *
     * @param color
     *            background color specification (for example {@code "white"} or {@code "transparent"})
     * @return this builder
     */
    public GMCommand background(String color) {
        return option("-background", requireNonBlank(color, "color"));
    }

    /**
     * Appends {@code -gravity <gravity>}.
     *
     * @param gravity
     *            gravity specification (for example {@code "center"})
     * @return this builder
     */
    public GMCommand gravity(String gravity) {
        return option("-gravity", requireNonBlank(gravity, "gravity"));
    }

    /**
     * Appends {@code -extent <width>x<height>}.
     *
     * @param width
     *            canvas width in pixels (must be positive)
     * @param height
     *            canvas height in pixels (must be positive)
     * @return this builder
     */
    public GMCommand extent(int width, int height) {
        requirePositiveDimensions(width, height);
        return option("-extent", width + "x" + height);
    }

    /**
     * Appends {@code -extent <width>x<height><+x|-x><+y|-y>}.
     *
     * @param width
     *            canvas width in pixels (must be positive)
     * @param height
     *            canvas height in pixels (must be positive)
     * @param x
     *            horizontal offset in pixels
     * @param y
     *            vertical offset in pixels
     * @return this builder
     */
    public GMCommand extent(int width, int height, int x, int y) {
        requirePositiveDimensions(width, height);
        return option("-extent", width + "x" + height + signedOffset(x) + signedOffset(y));
    }

    /**
     * Appends {@code -trim}.
     *
     * @return this builder
     */
    public GMCommand trim() {
        return flag("-trim");
    }

    /**
     * Appends {@code -bordercolor <color>}.
     *
     * @param color
     *            border color specification (for example {@code "transparent"})
     * @return this builder
     */
    public GMCommand borderColor(String color) {
        return option("-bordercolor", requireNonBlank(color, "color"));
    }

    /**
     * Appends {@code -border <width>x<height>}.
     *
     * @param width
     *            horizontal border width in pixels (must not be negative)
     * @param height
     *            vertical border height in pixels (must not be negative)
     * @return this builder
     */
    public GMCommand border(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("border width and height must not be negative");
        }
        return option("-border", width + "x" + height);
    }

    /**
     * Appends {@code -fuzz <value>} (or {@code -fuzz <value>%} when {@code percent} is {@code true}).
     *
     * @param value
     *            fuzz distance (finite, non-negative, and at most 100 when {@code percent} is {@code true})
     * @param percent
     *            whether {@code value} is a percentage
     * @return this builder
     */
    public GMCommand fuzz(double value, boolean percent) {
        if (!Double.isFinite(value) || value < 0.0 || (percent && value > MAX_PERCENT)) {
            throw new IllegalArgumentException(
                    percent ? "fuzz percent must be a finite number between 0 and 100"
                            : "fuzz value must be a finite non-negative number");
        }
        return option("-fuzz", percent ? value + "%" : Double.toString(value));
    }

    /**
     * Appends {@code -transparent <color>}.
     *
     * @param color
     *            color to make transparent
     * @return this builder
     */
    public GMCommand transparent(String color) {
        return option("-transparent", requireNonBlank(color, "color"));
    }

    /**
     * Appends {@code +dither}.
     *
     * @return this builder
     */
    public GMCommand noDither() {
        return flag("+dither");
    }

    /**
     * Appends {@code -colors <count>}.
     *
     * @param count
     *            maximum palette color count (must be positive)
     * @return this builder
     */
    public GMCommand colors(int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("colors count must be positive");
        }
        return option("-colors", Integer.toString(count));
    }

    /**
     * Appends {@code -colorspace <colorspace>}.
     *
     * @param colorspace
     *            target colorspace name (for example {@code "RGB"} or {@code "GRAY"})
     * @return this builder
     */
    public GMCommand colorspace(String colorspace) {
        return option("-colorspace", requireNonBlank(colorspace, "colorspace"));
    }

    /**
     * Appends {@code -interlace <type>}.
     *
     * @param type
     *            interlace scheme (for example {@code "None"}, {@code "Line"}, or {@code "Plane"})
     * @return this builder
     */
    public GMCommand interlace(String type) {
        return option("-interlace", requireNonBlank(type, "type"));
    }

    /**
     * Appends {@code -compose <method>}.
     *
     * @param method
     *            composite operator (for example {@code "Over"} or {@code "CopyOpacity"})
     * @return this builder
     */
    public GMCommand compose(String method) {
        return option("-compose", requireNonBlank(method, "method"));
    }

    /**
     * Appends {@code -geometry <geometry>}.
     *
     * @param geometry
     *            GraphicsMagick geometry specification
     * @return this builder
     */
    public GMCommand geometry(String geometry) {
        return option("-geometry", requireNonBlank(geometry, "geometry"));
    }

    /**
     * Appends {@code -coalesce}.
     *
     * @return this builder
     */
    public GMCommand coalesce() {
        return flag("-coalesce");
    }

    /**
     * Appends {@code -deconstruct}.
     *
     * @return this builder
     */
    public GMCommand deconstruct() {
        return flag("-deconstruct");
    }

    /**
     * Appends {@code -define <key>=<value>}.
     *
     * @param key
     *            definition key (must not be blank or contain whitespace)
     * @param value
     *            definition value (may be empty, must not be null)
     * @return this builder
     */
    public GMCommand define(String key, String value) {
        requireNonBlank(key, "key");
        if (containsWhitespace(key)) {
            throw new IllegalArgumentException("key must not contain whitespace");
        }
        Objects.requireNonNull(value, "value");
        return option("-define", key + "=" + value);
    }

    /**
     * Appends {@code -quality <quality>}.
     *
     * @param quality
     *            image quality value (0 to 100 inclusive, finite)
     * @return this builder
     */
    public GMCommand quality(double quality) {
        if (!Double.isFinite(quality) || quality < MIN_QUALITY || quality > MAX_QUALITY) {
            throw new IllegalArgumentException("quality must be a finite number between 0 and 100");
        }
        return option("-quality", Double.toString(quality));
    }

    /**
     * Appends {@code +profile *}.
     *
     * @return this builder
     */
    public GMCommand stripProfiles() {
        return option("+profile", "*");
    }

    /**
     * Appends {@code -limit threads <threads>}.
     *
     * @param threads
     *            maximum number of threads (must be positive)
     * @return this builder
     */
    public GMCommand limitThreads(int threads) {
        if (threads <= 0) {
            throw new IllegalArgumentException("threads must be positive");
        }
        args.add("-limit");
        args.add("threads");
        args.add(Integer.toString(threads));
        return this;
    }

    /**
     * Sets a per-command execution timeout override used by {@link #execute(GMExecutor)}.
     * A zero or negative duration disables the timeout for this command.
     *
     * @param timeout
     *            timeout duration override
     * @return this builder
     */
    public GMCommand timeout(Duration timeout) {
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        return this;
    }

    /**
     * Returns an immutable copy of the command and its arguments.
     *
     * @return immutable command list
     */
    public List<String> toCommandList() {
        return List.copyOf(args);
    }

    /**
     * Executes this command using the given {@link GMExecutor}.
     *
     * @param executor
     *            the executor to run the command against
     * @return the output returned by GraphicsMagick
     * @throws IOException
     *             when GraphicsMagick encounters an IO error
     * @throws GMException
     *             when GraphicsMagick returns a non-IO error
     * @throws GMServiceException
     *             when communicating with the GraphicsMagick process fails
     */
    public String execute(GMExecutor executor) throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(executor, "executor");
        Duration configuredTimeout = this.timeout;
        return configuredTimeout != null
                ? executor.execute(toCommandList(), configuredTimeout)
                : executor.execute(toCommandList());
    }

    /**
     * Executes this command using the given {@link GMExecutor} with an explicit timeout override.
     *
     * @param executor
     *            the executor to run the command against
     * @param timeout
     *            per-command timeout override (zero or negative disables timeout)
     * @return the output returned by GraphicsMagick
     * @throws IOException
     *             when GraphicsMagick encounters an IO error
     * @throws GMException
     *             when GraphicsMagick returns a non-IO error
     * @throws GMServiceException
     *             when communicating with the GraphicsMagick process fails
     */
    public String execute(GMExecutor executor, Duration timeout)
            throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(executor, "executor");
        Objects.requireNonNull(timeout, "timeout");
        return executor.execute(toCommandList(), timeout);
    }

    private static void requirePositiveDimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width and height must be positive");
        }
    }

    private static String signedOffset(int offset) {
        return offset >= 0 ? "+" + offset : Integer.toString(offset);
    }

    private static String prefixedPath(String format, String path) {
        requireNonBlank(format, "format");
        if (format.indexOf(':') >= 0 || containsWhitespace(format)) {
            throw new IllegalArgumentException("format must not contain ':' or whitespace");
        }
        return format + ":" + path;
    }

    private static boolean containsWhitespace(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static String requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
