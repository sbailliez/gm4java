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
package org.gm4java.engine;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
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

    private final List<String> args = new ArrayList<>();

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
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width and height must be positive");
        }
        return option("-resize", width + "x" + height);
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
        return executor.execute(toCommandList());
    }

    private static String requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
