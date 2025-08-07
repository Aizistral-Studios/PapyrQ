package com.aizistral.qrbackup;

import static com.aizistral.qrbackup.Main.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.List;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;

import com.google.common.primitives.Bytes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import lombok.NonNull;
import lombok.experimental.UtilityClass;

@UtilityClass
public class QRDecoder {

	public void decode(@NonNull Path input, @NonNull Path output, String encryptionKey) throws IOException {
		if (!Files.isRegularFile(input))
			throw new IOException("Input file doesn't exist: " + input);
		else if (Files.exists(output))
			throw new IOException("Output file already exists: " + output);

		List<String> strings = loadStringArray(input);

		byte[] bytes = new byte[0];
		int size = -1;
		int tailBytes = -1;

		for (int i = 0; i < strings.size(); i++) {
			String seg = strings.get(i);
			byte[] chunkBytes = Base64.getDecoder().decode(seg);

			LOGGER.log("MD5 of chunk " + (i + 1) + " is: " + DigestUtils.md5Hex(seg).toUpperCase());

			if (i == 0) {
				size = BitUtils.byteArrayToInt(BitUtils.firstNBytes(chunkBytes, 4));
				chunkBytes = BitUtils.lastNBytes(chunkBytes, 1020);
				tailBytes = (size + 4) % 1024;

				int expectedChunks = (size + 1023) / 1024;

				if (strings.size() != expectedChunks)
					throw new IOException("Expected " + expectedChunks + " chunks, received: " + strings.size());
			}

			if (i == strings.size() - 1) {
				chunkBytes = BitUtils.firstNBytes(chunkBytes, tailBytes);
			}

			bytes = Bytes.concat(bytes, chunkBytes);
		}

		if (size < 0)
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

}
