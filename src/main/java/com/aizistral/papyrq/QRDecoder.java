/*******************************************************************************
 * This file is part of PapyrQ, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2025 Aizistral <https://github.com/Aizistral>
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

import static com.aizistral.papyrq.Main.*;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import com.google.common.collect.ImmutableList;
import com.google.common.primitives.Bytes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.ChecksumException;
import com.google.zxing.DecodeHintType;
import com.google.zxing.FormatException;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.multi.qrcode.QRCodeMultiReader;
import com.google.zxing.qrcode.QRCodeReader;

import lombok.NonNull;
import lombok.Value;
import lombok.experimental.UtilityClass;

@UtilityClass
public class QRDecoder {
	private static final List<String> SUPPORTED_IMAGE_EXTENSIONS = ImmutableList.of(
			"jpg", "jpeg", "png", "gif", "webp", "bmp"
			);

	public void decode(
			@NonNull Path input,
			@NonNull Path output,
			@Nullable String encryptionKey,
			@NonNull DecoderMode mode
			) throws IOException {
		LOGGER.log("Trying to decode QR codes from %s in mode: %s", input, mode);

		switch (mode) {
		case JSON:
			decode(loadJsonStringArray(input), output, encryptionKey);
			return;
		case IMAGES:
			decode(loadImageGroup(input), output, encryptionKey);
			return;
		default:
			throw new UnsupportedOperationException("Unsupported mode: " + mode);
		}
	}

	private void decode(
			@NonNull List<String> strings,
			@NonNull Path output,
			@Nullable String encryptionKey
			) throws IOException {
		if (Files.exists(output))
			throw new IOException("Output file already exists: " + output);

		int size = -1;
		int tailBytes = -1;
		List<ParsedChunk> parsedChunks = new ArrayList<>();
		int expectedChunks = -1;

		for (int i = 0; i < strings.size(); i++) {
			String seg = strings.get(i);
			byte[] chunkBytes = Base64.getDecoder().decode(seg);
			String chunkHashMD5 = DigestUtils.md5Hex(seg).toUpperCase();

			LOGGER.log("MD5 of chunk " + (i + 1) + " is: " + chunkHashMD5);

			short schema = BitUtils.bytesToShort(
					chunkBytes[chunkBytes.length - 4],
					chunkBytes[chunkBytes.length - 3]
					);

			if (schema != Main.SCHEMA_VERSION)
				throw new IOException(String.format("Unsupported schema version: expected %s, found %s!",
						Main.SCHEMA_VERSION, schema));

			short chunkIndex = BitUtils.bytesToShort(
					chunkBytes[chunkBytes.length - 2],
					chunkBytes[chunkBytes.length - 1]
					);

			LOGGER.log("Index of chunk " + (i + 1) + " is: " + (chunkIndex + 1));

			if (chunkIndex == 0) {
				size = BitUtils.byteArrayToInt(BitUtils.firstNBytes(chunkBytes, 4));
				chunkBytes = BitUtils.lastNBytes(chunkBytes, 1020);
				tailBytes = (size + 4) % 1020;
				expectedChunks = (size + 1019) / 1020;
			}

			chunkBytes = BitUtils.firstNBytes(chunkBytes, chunkBytes.length - 4);
			parsedChunks.add(ParsedChunk.of(chunkIndex, chunkBytes, chunkHashMD5));
		}

		if (expectedChunks <= 0)
			throw new IOException("Failed to find head chunk! Invalid expected chunk count: " + expectedChunks);

		ParsedChunk[] sortedChunks = new ParsedChunk[expectedChunks];

		for (ParsedChunk chunk : parsedChunks) {
			int chunkIndex = chunk.getIndex();
			String chunkMD5 = chunk.getHashMD5();

			try {
				if (sortedChunks[chunkIndex] != null)
					throw new IOException(String.format("Duplicate chunk detected; chunk %s wants to"
							+ " occupy index %s, which is already occupied by chunk %s!",
							chunkMD5, chunkIndex + 1, sortedChunks[chunkIndex].getHashMD5()));


				sortedChunks[chunkIndex] = chunk;
			} catch (ArrayIndexOutOfBoundsException ex) {
				throw new IOException(String.format("Failed to place chunk %s due to invalid index: %s."
						+ " Available array size: %s.", chunkMD5, chunkIndex + 1, sortedChunks.length));
			}
		}

		byte[] bytes = new byte[0];

		List<Integer> missingIDs = new ArrayList<>();

		for (int i = 0; i < sortedChunks.length; i++) {
			ParsedChunk chunk = sortedChunks[i];

			if (chunk == null) {
				missingIDs.add(Integer.valueOf(i + 1));
			} else if (missingIDs.isEmpty()) {
				byte[] contentBytes = chunk.getContentBytes();

				if (chunk.getIndex() == (expectedChunks - 1)) {
					assert tailBytes >= 0;
					contentBytes = BitUtils.firstNBytes(contentBytes, tailBytes);
				}

				bytes = Bytes.concat(bytes, contentBytes);
			}
		}

		if (!missingIDs.isEmpty())
			throw new IOException("Failed to locate chunks with indexes: " + missingIDs);
		else if (size < 0)
			throw new IOException("Improper byte size of target: " + size);

		if (StringUtils.isNotBlank(encryptionKey)) {
			bytes = EncryptionUtils.decrypt(bytes, encryptionKey);
		}

		LOGGER.log("Writing decoded file...");
		Files.write(output, bytes);
		LOGGER.log("File deposited.");
	}

	private List<String> loadImageGroup(@NonNull Path input) throws IOException {
		if (!Files.isDirectory(input))
			throw new IOException("Input folder doesn't exist: " + input);

		List<Path> images = Files.list(input)
				.filter(Files::isRegularFile)
				.filter(path -> {
					return FilenameUtils.isExtension(path.getFileName().toString(), SUPPORTED_IMAGE_EXTENSIONS);
				})
				.collect(Collectors.toList());

		LOGGER.log("Detected following images: " + images);

		List<String> parsedStrings = new ArrayList<>();

		for (Path imagePath : images) {
			BufferedImage image = ImageIO.read(imagePath.toFile());

			if (image == null)
				throw new IOException("Cannot process format of image: " + imagePath);

			BufferedImageLuminanceSource source = new BufferedImageLuminanceSource(image);
			BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));

			Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
			hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
			hints.put(DecodeHintType.POSSIBLE_FORMATS, ImmutableList.of(BarcodeFormat.QR_CODE));

			QRCodeReader reader = new QRCodeReader();
			Result result;

			try {
				result = reader.decode(bitmap, hints);
			} catch (Exception ex) {
				throw new IOException("Failed to parse QR code from: " + imagePath, ex);
			}

			//if (results.length > 6)
			//	throw new IOException(String.format("Invalid number of QR codes in '%s': expected <=6, got %s.",
			//			imagePath, results.length));

			LOGGER.log("Found 1 QR code in '%s'.", imagePath);

			String resultText = result.getText();

			if (StringUtils.isBlank(resultText))
				throw new IOException(String.format("Invalid text recovered from image '%s': '%s'",
						imagePath, resultText));

			parsedStrings.add(resultText);
		}

		if (parsedStrings.isEmpty())
			throw new IOException("Failed to detect any QR codes!");

		return parsedStrings;
	}

	private List<String> loadJsonStringArray(@NonNull Path input) throws IOException {
		if (!Files.isRegularFile(input))
			throw new IOException("Input file doesn't exist: " + input);

		Gson gson = new GsonBuilder().create();

		try (BufferedReader reader = Files.newBufferedReader(input, StandardCharsets.UTF_8)) {
			List<String> stringList = gson.fromJson(reader, new TypeToken<List<String>>() {});
			return stringList;
		} catch (Exception ex) {
			throw new IOException("Failed to parse JSON: " + input, ex);
		}
	}

	@Value(staticConstructor = "of")
	private class ParsedChunk {
		private int index;
		private @NonNull byte[] contentBytes;
		private @NonNull String hashMD5;
	}

	public static enum DecoderMode {
		JSON,
		IMAGES;
	}

}
