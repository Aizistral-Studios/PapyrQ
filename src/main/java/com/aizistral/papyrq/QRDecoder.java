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

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;

import com.google.common.primitives.Bytes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import lombok.NonNull;
import lombok.Value;
import lombok.experimental.UtilityClass;

@UtilityClass
public class QRDecoder {

	public void decode(@NonNull Path input, @NonNull Path output, String encryptionKey) throws IOException {
		if (!Files.isRegularFile(input))
			throw new IOException("Input file doesn't exist: " + input);
		else if (Files.exists(output))
			throw new IOException("Output file already exists: " + output);

		List<String> strings = loadStringArray(input);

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

	private List<String> loadStringArray(Path input) throws IOException {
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
		private byte[] contentBytes;
		private String hashMD5;
	}

}
