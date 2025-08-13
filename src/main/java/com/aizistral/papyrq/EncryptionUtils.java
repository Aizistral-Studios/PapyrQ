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

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.codec.digest.DigestUtils;

import com.google.common.primitives.Bytes;

import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

@UtilityClass
class EncryptionUtils {

	@SneakyThrows
	public byte[] encrypt(byte[] bytes, String password) {
		SecretKey key = getEncryptionKey(password);

		byte[] iv = new byte[12];
		SecureRandom secureRandom = new SecureRandom();
		secureRandom.nextBytes(iv);

		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));

		return Bytes.concat(iv, cipher.doFinal(bytes));
	}

	@SneakyThrows
	public byte[] decrypt(byte[] bytes, String password) {
		SecretKey key = getEncryptionKey(password);

		byte[] iv = BitUtils.firstNBytes(bytes, 12);
		byte[] encryptedContent = BitUtils.lastNBytes(bytes, bytes.length - iv.length);

		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));

		return cipher.doFinal(encryptedContent);
	}

	private SecretKey getEncryptionKey(String password) {
		byte[] keyBytes = DigestUtils.sha256(password);
		return new SecretKeySpec(keyBytes, "AES");
	}

}
