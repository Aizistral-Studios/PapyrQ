/*******************************************************************************
 * This file is part of PapyrQ, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2025-2026 Aizistral <https://github.com/Aizistral>
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 *******************************************************************************/
package com.aizistral.papyrq;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ImageSplitter {
	private static final int ROWS = 3;
	private static final int COLUMNS = 2;

	public static void main(String[] args) {
		if (args.length != 1) {
			System.out.println("[ERROR] Expected exactly one argument: path to directory.");
			System.out.println("Usage: java ImageSplitter <directory>");
			System.exit(1);
		}

		Path directory = Paths.get(args[0]);

		System.out.println("[CHECK] Checking path: " + directory.toAbsolutePath());

		if (!Files.exists(directory)) {
			System.out.println("[ERROR] Path does not exist: " + directory.toAbsolutePath());
			System.exit(1);
		}

		if (!Files.isDirectory(directory)) {
			System.out.println("[ERROR] Path is not a directory: " + directory.toAbsolutePath());
			System.exit(1);
		}

		List<Path> images;

		try {
			images = findImages(directory);
		} catch (IOException e) {
			System.out.println("[ERROR] Could not read directory: " + e.getMessage());
			System.exit(1);
			return;
		}

		System.out.println("[SCAN] Found " + images.size() + " image(s) to process.");

		int succeeded = 0;
		int failed = 0;

		for (Path image : images) {
			System.out.println();
			System.out.println("============================================================");
			System.out.println("[PROCESS] " + image.toAbsolutePath());

			if (processImage(image)) {
				succeeded++;
			} else {
				failed++;
			}
		}

		System.out.println();
		System.out.println("============================================================");
		System.out.println("[DONE] Processing finished.");
		System.out.println("[DONE] Successfully processed: " + succeeded);
		System.out.println("[DONE] Failed/skipped:         " + failed);
	}

	/**
	 * Takes a snapshot of matching files before processing starts.
	 *
	 * This is important because newly generated *_1.png, *_2.png, etc. files
	 * must not themselves be picked up and processed during the same run.
	 */
	private static List<Path> findImages(Path directory) throws IOException {
		List<Path> images = new ArrayList<Path>();

		System.out.println("[SCAN] Opening directory: " + directory.toAbsolutePath());

		try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
			for (Path entry : stream) {
				System.out.println("[SCAN] Examining: " + entry.getFileName());

				if (!Files.isRegularFile(entry)) {
					System.out.println("[SCAN] Skipping non-file: " + entry.getFileName());
					continue;
				}

				if (isSupportedExtension(entry)) {
					System.out.println("[SCAN] Image candidate found: " + entry.getFileName());
					images.add(entry);
				} else {
					System.out.println("[SCAN] Skipping unsupported extension: "
							+ entry.getFileName());
				}
			}
		}

		// Deterministic processing order.
		Collections.sort(images, new Comparator<Path>() {
			@Override
			public int compare(Path a, Path b) {
				return a.getFileName().toString().compareToIgnoreCase(
						b.getFileName().toString());
			}
		});

		return images;
	}

	private static boolean isSupportedExtension(Path path) {
		String name = path.getFileName().toString();
		int dot = name.lastIndexOf('.');

		if (dot < 0 || dot == name.length() - 1)
			return false;

		String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);

		return extension.equals("jpg")
				|| extension.equals("jpeg")
				|| extension.equals("png")
				|| extension.equals("gif")
				|| extension.equals("webp")
				|| extension.equals("bmp");
	}

	private static boolean processImage(Path source) {
		BufferedImage image;

		System.out.println("[READ] Opening image: " + source.toAbsolutePath());

		try {
			image = ImageIO.read(source.toFile());
		} catch (IOException e) {
			System.out.println("[ERROR] Failed to read image: " + e.getMessage());
			System.out.println("[KEEP] Original will not be deleted.");
			return false;
		} catch (RuntimeException e) {
			System.out.println("[ERROR] Image decoder failed: " + e.getMessage());
			System.out.println("[KEEP] Original will not be deleted.");
			return false;
		}

		if (image == null) {
			System.out.println("[ERROR] No ImageIO decoder could decode this file.");
			System.out.println("[ERROR] If this is a WebP image, install a Java 8-compatible");
			System.out.println("        ImageIO WebP plugin on the application's classpath.");
			System.out.println("[KEEP] Original will not be deleted.");
			return false;
		}

		int width = image.getWidth();
		int height = image.getHeight();

		System.out.println("[READ] Image decoded successfully.");
		System.out.println("[INFO] Resolution: " + width + " x " + height);

		int blockWidth = width / COLUMNS;
		int blockHeight = height / ROWS;

		if (blockWidth <= 0 || blockHeight <= 0) {
			System.out.println("[ERROR] Image is too small to split into "
					+ ROWS + " rows and " + COLUMNS + " columns.");
			System.out.println("[KEEP] Original will not be deleted.");
			return false;
		}

		/*
		 * Any pixels that prevent equal-sized blocks are placed BETWEEN
		 * blocks rather than at an outer edge.
		 *
		 * Width has at most one excess pixel:
		 *
		 *   [block] [dropped pixel] [block]
		 *
		 * Height has at most two excess pixels. They are distributed over
		 * the two boundaries between the three rows:
		 *
		 *   [row]
		 *   [optional dropped row]
		 *   [row]
		 *   [optional dropped row]
		 *   [row]
		 */
		int horizontalGap = width - (blockWidth * COLUMNS);

		int verticalRemainder = height - (blockHeight * ROWS);
		int firstVerticalGap = verticalRemainder >= 1 ? 1 : 0;
		int secondVerticalGap = verticalRemainder >= 2 ? 1 : 0;

		int[] xPositions = new int[] {
				0,
				blockWidth + horizontalGap
		};

		int[] yPositions = new int[] {
				0,
				blockHeight + firstVerticalGap,
				(blockHeight * 2) + firstVerticalGap + secondVerticalGap
		};

		System.out.println("[INFO] Block size: " + blockWidth + " x " + blockHeight);
		System.out.println("[INFO] Dropped vertical pixel columns: " + horizontalGap);
		System.out.println("[INFO] Dropped horizontal pixel rows: " + verticalRemainder);

		List<Path> destinations = buildDestinationPaths(source);

		/*
		 * Refuse to overwrite anything.
		 *
		 * Apart from protecting existing files, this also handles a case such
		 * as having both "photo.jpg" and an existing "photo_1.png" in the
		 * source directory.
		 */
		for (Path destination : destinations) {
			System.out.println("[CHECK] Checking destination: "
					+ destination.toAbsolutePath());

			if (Files.exists(destination)) {
				System.out.println("[ERROR] Destination already exists: "
						+ destination.toAbsolutePath());
				System.out.println("[KEEP] No blocks will be written and the original "
						+ "will not be deleted.");
				return false;
			}
		}

		List<Path> createdFiles = new ArrayList<Path>();

		try {
			int blockNumber = 1;

			for (int row = 0; row < ROWS; row++) {
				for (int column = 0; column < COLUMNS; column++) {
					int x = xPositions[column];
					int y = yPositions[row];

					Path destination = destinations.get(blockNumber - 1);

					System.out.println(
							"[CROP] Block " + blockNumber
							+ ": x=" + x
							+ ", y=" + y
							+ ", width=" + blockWidth
							+ ", height=" + blockHeight);

					BufferedImage block = image.getSubimage(
							x,
							y,
							blockWidth,
							blockHeight);

					System.out.println("[WRITE] Creating: "
							+ destination.toAbsolutePath());

					/*
					 * CREATE_NEW protects against a destination suddenly
					 * appearing between the earlier existence check and
					 * this write.
					 */
					try (OutputStream output = Files.newOutputStream(
							destination,
							StandardOpenOption.CREATE_NEW,
							StandardOpenOption.WRITE)) {

						// The filesystem entry now exists, so remember it for
						// cleanup in case this or a later write fails.
						createdFiles.add(destination);

						boolean writerFound = ImageIO.write(block, "png", output);

						if (!writerFound)
							throw new IOException("No PNG ImageIO writer is available.");
					}

					System.out.println("[WRITE] Saved block " + blockNumber
							+ ": " + destination.getFileName());

					blockNumber++;
				}
			}
		} catch (IOException e) {
			System.out.println("[ERROR] Could not save all blocks: " + e.getMessage());
			cleanupCreatedFiles(createdFiles);
			System.out.println("[KEEP] Original will not be deleted.");
			return false;
		} catch (RuntimeException e) {
			System.out.println("[ERROR] Unexpected error while creating blocks: "
					+ e.getMessage());
			cleanupCreatedFiles(createdFiles);
			System.out.println("[KEEP] Original will not be deleted.");
			return false;
		}

		System.out.println("[DELETE] All six blocks were saved successfully.");
		System.out.println("[DELETE] Deleting original: " + source.toAbsolutePath());

		try {
			Files.delete(source);
			System.out.println("[DELETE] Original deleted successfully.");
		} catch (IOException e) {
			System.out.println("[ERROR] Could not delete original: " + e.getMessage());
			System.out.println("[WARN] The six generated blocks remain on disk.");
			return false;
		}

		return true;
	}

	private static List<Path> buildDestinationPaths(Path source) {
		String filename = source.getFileName().toString();
		int dot = filename.lastIndexOf('.');

		String baseName = dot >= 0
				? filename.substring(0, dot)
						: filename;

		Path parent = source.getParent();
		List<Path> destinations = new ArrayList<Path>(6);

		for (int i = 1; i <= 6; i++) {
			destinations.add(parent.resolve(baseName + "_" + i + ".png"));
		}

		return destinations;
	}

	/**
	 * Removes blocks produced during a failed operation so that an image is
	 * either completely processed or left with its original file intact.
	 */
	private static void cleanupCreatedFiles(List<Path> createdFiles) {
		System.out.println("[CLEANUP] Removing partially generated output files.");

		for (Path path : createdFiles) {
			System.out.println("[DELETE] Removing partial output: "
					+ path.toAbsolutePath());

			try {
				Files.deleteIfExists(path);
				System.out.println("[DELETE] Removed: " + path.getFileName());
			} catch (IOException e) {
				System.out.println("[ERROR] Could not remove partial output "
						+ path.toAbsolutePath() + ": " + e.getMessage());
			}
		}
	}

}
