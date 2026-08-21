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

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.codec.digest.DigestUtils;

import com.google.common.primitives.Bytes;

import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

@UtilityClass
class EncryptionUtils {
	private static final int SALT_BYTES = 16;
	private static final int IV_BYTES = 12;
	private static final int GCM_TAG_BITS = 128;

	private static final int PBKDF2_ITERATIONS = 150_000;
	private static final int AES_KEY_BITS = 256;

	private static final SecureRandom RANDOM = new SecureRandom();

	@SneakyThrows
	public byte[] encrypt(byte[] payload, String password) {
		byte[] salt = randomBytes(SALT_BYTES);
		byte[] iv = randomBytes(IV_BYTES);
		SecretKey key = getEncryptionKey(password, salt);

		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));

		ByteArrayOutputStream output = new ByteArrayOutputStream();

		output.write(salt);
		output.write(iv);
		output.write(cipher.doFinal(payload));

		return output.toByteArray();
	}

	@SneakyThrows
	public byte[] decrypt(byte[] bytes, String password) {
		ByteBuffer buffer = ByteBuffer.wrap(bytes);

		byte[] salt = new byte[SALT_BYTES];
		buffer.get(salt);

		byte[] iv = new byte[IV_BYTES];
		buffer.get(iv);

		byte[] cipherBytes = new byte[buffer.remaining()];
		buffer.get(cipherBytes);

		SecretKey key = getEncryptionKey(password, salt);

		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));

		return cipher.doFinal(cipherBytes);
	}

	@SneakyThrows
	private SecretKey getEncryptionKey(String password, byte[] salt) {
		PBEKeySpec spec = new PBEKeySpec(
				password.toCharArray(),
				salt,
				PBKDF2_ITERATIONS,
				AES_KEY_BITS
				);

		SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
		byte[] keyBytes = factory.generateSecret(spec).getEncoded();

		return new SecretKeySpec(keyBytes, "AES");
	}

	private byte[] randomBytes(int length) {
		byte[] bytes = new byte[length];
		RANDOM.nextBytes(bytes);
		return bytes;
	}

}
