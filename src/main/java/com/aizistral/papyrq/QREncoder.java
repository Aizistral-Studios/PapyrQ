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

import static com.aizistral.papyrq.Main.*;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Random;

import javax.imageio.ImageIO;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.primitives.Bytes;

import io.nayuki.qrcodegen.QrCode;
import io.nayuki.qrcodegen.QrCode.Ecc;
import io.nayuki.qrcodegen.QrSegment;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

@UtilityClass
public class QREncoder {
	private final int MAX_FILE_BYTES = 1_048_576;
	private final int SIZE_X = 826;
	private final int SIZE_Y = 1169;

	public void encode(@NonNull Path input, @NonNull Path output, String encryptionKey) throws IOException {
		if (!Files.isRegularFile(input))
			throw new IOException("Invalid input file: " + input);
		else if (Files.exists(output))
			throw new IOException("Cannot save to " + output + " as it already exists!");

		List<DataBlock> blocks = processFile(input, encryptionKey);
		Main.LOGGER.log("Loaded " + blocks.size() + " data blocks.");

		List<List<DataBlock>> parts = Lists.partition(blocks, 6);
		Main.LOGGER.log("Partitioned into " + parts.size() + " pages.");

		List<BufferedImage> pages = new ArrayList<>();

		for (int i = 0; i < parts.size(); i++) {
			Main.LOGGER.log("Generating page #: " + (i + 1));
			List<DataBlock> part = parts.get(i);
			int startIndex = i * 6;

			BufferedImage image = makeImage(part, startIndex, blocks.size());
			image = image.getSubimage(0, 0, image.getWidth() - 5, image.getHeight());
			pages.add(image);
			Main.LOGGER.log("Page generated successfully.");
		}

		writeAsPDF(output, pages);
	}

	private static List<DataBlock> processFile(Path file, String encryptionKey) throws IOException {
		Main.LOGGER.log("Parsing file: " + file);

		byte[] bytes = Files.readAllBytes(file);
		int size = bytes.length;

		if (size < 8)
			throw new IOException("File size should be at least 8 bytes, received: " + size);
		else if (size > MAX_FILE_BYTES)
			throw new IOException("File size should be at most " + MAX_FILE_BYTES + " bytes, received: "  + size);

		if (StringUtils.isNotBlank(encryptionKey)) {
			bytes = EncryptionUtils.encrypt(bytes, encryptionKey);
			size = bytes.length;
		}

		long rngSeed = BitUtils.byteArrayToLong(
				bytes[0], bytes[1], bytes[2], bytes[3],
				bytes[4], bytes[5], bytes[6], bytes[7]
				) * 13L ^ 447300174271L;

		Main.LOGGER.log("Padding RNG seed: " + rngSeed);

		bytes = Bytes.concat(BitUtils.intToByteArray(size), bytes);

		List<byte[]> chunks = BitUtils.splitIntoChunks(bytes, 1020, new Random(rngSeed));
		ImmutableList.Builder<DataBlock> blocks = ImmutableList.builder();

		if (chunks.size() > Short.MAX_VALUE)
			throw new IOException("Chunk count should be at most " + Short.MAX_VALUE + ", got:" + chunks.size());

		Main.LOGGER.log("Encoding %s chunks...", chunks.size());

		for (int i = 0; i < chunks.size(); i++) {
			byte[] chunk = chunks.get(i);

			chunk = Bytes.concat(chunk, BitUtils.shortToByteArray(Main.SCHEMA_VERSION));
			chunk = Bytes.concat(chunk, BitUtils.shortToByteArray((short) i));

			if (chunk.length != 1024)
				throw new IllegalStateException("Byte chunk size is not 1024!");

			String base64Str = Base64.getEncoder().encodeToString(chunk);

			if (base64Str.length() != 1368)
				throw new IllegalStateException("Invalid Base64 string length: " + base64Str.length());

			String md5Hash = DigestUtils.md5Hex(base64Str).toUpperCase();

			if (md5Hash.length() != 32)
				throw new IllegalStateException("Invalid MD5 hash length: " + md5Hash.length());

			QrCode qrCode = QrCode.encodeSegments(QrSegment.makeSegments(base64Str), Ecc.MEDIUM, 30, 30, -1, true);

			if (qrCode.version != 30)
				throw new IllegalStateException("Invalid QR code version: " + qrCode.version);
			else if (qrCode.size != 137)
				throw new IllegalStateException("Invalid QR code size: " + qrCode.size);

			DataBlock block = new DataBlock(bytes, base64Str, md5Hash, qrCode);
			blocks.add(block);
		}

		Main.LOGGER.log("Parsing successful.");
		return blocks.build();
	}

	private static BufferedImage makeImage(List<DataBlock> blocks, int startIndex, int totalBlocks) {
		if (blocks.size() > 6)
			throw new IllegalArgumentException("Too many blocks: " + blocks.size());

		BufferedImage image = new BufferedImage(SIZE_X, SIZE_Y, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, SIZE_X, SIZE_Y);
		graphics.setColor(Color.BLACK);

		graphics.fillRect((SIZE_X / 2) - 2, 0, 5, SIZE_Y);
		graphics.fillRect(0, (SIZE_Y / 3) - 2, SIZE_X, 5);
		graphics.fillRect(0, (SIZE_Y * 2 / 3) - 2, SIZE_X, 5);

		Point[] points = new Point[6];

		points[0] = new Point(0, 0);
		points[1] = new Point((SIZE_X / 2) + 3, 0);
		points[2] = new Point(0, (SIZE_Y / 3) + 3);
		points[3] = new Point((SIZE_X / 2) + 3, (SIZE_Y / 3) + 3);
		points[4] = new Point(0, (SIZE_Y * 2 / 3) + 3);
		points[5] = new Point((SIZE_X / 2) + 3, (SIZE_Y * 2 / 3) + 3);

		Font font = new Font("Cascadia Code", Font.PLAIN + Font.BOLD, 12);
		graphics.setFont(font);

		for (int i = 0; i < blocks.size(); i++) {
			Point point = points[i];
			DataBlock block = blocks.get(i);
			QrCode code = block.getQrCode();

			//graphics.setColor(Color.LIGHT_GRAY);
			//graphics.fillRect(point.x, point.y, 5, 5);

			//graphics.setColor(Color.LIGHT_GRAY);
			//graphics.fillRect(point.x + 50, point.y + 40, 274, 274);
			graphics.setColor(Color.BLACK);

			for (int qx = 0; qx < code.size; qx++) {
				for (int qy = 0; qy < code.size; qy++) {
					if (code.getModule(qx, qy)) {
						graphics.fillRect(point.x + 50 + qx * 2, point.y + 40 + qy * 2, 2, 2);
					}
				}
			}

			graphics.drawString("MD5: " + block.getMd5Hash(), point.x + 50, point.y + 40 + 274 + 25);
			graphics.drawString("INDEX: " + (1 + startIndex + i) + "/" + totalBlocks, point.x + 50, point.y + 40 + 274 + 40);
		}

		return image;
	}

	private static void writeAsPNG(Path file, BufferedImage image) throws IOException {
		ImageIO.write(image, "png", file.toFile());
	}

	private static void writeAsPDF(Path file, BufferedImage image) throws IOException {
		writeAsPDF(file, Lists.newArrayList(image));
	}

	private static void writeAsPDF(Path file, List<BufferedImage> images) throws IOException {
		try (PDDocument doc = new PDDocument()) {
			for (BufferedImage image : images) {
				PDPage page = new PDPage(PDRectangle.A4);
				doc.addPage(page);

				PDImageXObject pdImage = LosslessFactory.createFromImage(doc, image);

				// Page size in points (1 point = 1/72 inch)
				float pageWidth = page.getMediaBox().getWidth();
				float pageHeight = page.getMediaBox().getHeight();

				// Image size in points at 100 DPI
				float imageWidth = image.getWidth() * 72f / 100f;
				float imageHeight = image.getHeight() * 72f / 100f;

				// Scale factor to fit the image into the page without stretching
				float scale = Math.min(pageWidth / imageWidth, pageHeight / imageHeight);

				// Final dimensions
				float drawWidth = imageWidth * scale;
				float drawHeight = imageHeight * scale;

				// Center the image
				float x = (pageWidth - drawWidth) / 2f;
				float y = (pageHeight - drawHeight) / 2f;

				try (PDPageContentStream contentStream = new PDPageContentStream(doc, page)) {
					contentStream.drawImage(pdImage, x, y, drawWidth, drawHeight);
				}
			}

			if (!Files.exists(file)) {
				doc.save(file.toFile());
				Main.LOGGER.log("Encoded QR PDF file saved successfully.");
			}
		}
	}

}
