package com.aizistral.qrbackup;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Random;

import javax.imageio.ImageIO;

import org.apache.commons.codec.digest.DigestUtils;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.primitives.Bytes;

import io.nayuki.qrcodegen.QrCode;
import io.nayuki.qrcodegen.QrCode.Ecc;
import io.nayuki.qrcodegen.QrSegment;

public class MainImage {
	private static final int SIZE_X = 826;
	private static final int SIZE_Y = 1169;

	public static void main(String... args) throws Exception {
		//		byte[] bytes = new byte[1024];
		//		new Random().nextBytes(bytes);
		//
		//		String base64Str = Base64.getEncoder().encodeToString(bytes);
		//		QrCode code = QrCode.encodeSegments(QrSegment.makeSegments(base64Str), Ecc.MEDIUM, 30, 30, -1, true);
		//
		//		System.out.println("Base64 Size: " + base64Str.length());
		//		System.out.println("QRCode Size: " + code.size);
		//		System.out.println("QRCode Version: " + code.version);
		//
		//		System.out.println("Random: " + DigestUtils.md5Hex("ashfhsgfwhe").toUpperCase());
		//		writeImage(Paths.get("./blank_test.png"));

		//		List<DataBlock> blocks = parseFile(Paths.get("./testimage_large.jpg"));
		//		System.out.println("Loaded " + blocks.size() + " data blocks.");
		//
		//		List<List<DataBlock>> parts = Lists.partition(blocks, 6);
		//		System.out.println("Partitioned into " + parts.size() + " pages.");
		//
		//		for (int i = 0; i < parts.size(); i++) {
		//			List<DataBlock> part = parts.get(i);
		//			int startIndex = i * 6;
		//
		//			writeImage(Paths.get("./testimage-encoded_large_" + i + ".png"), part, startIndex, blocks.size());
		//		}
		//
		//		System.out.println("Program completed succesfully.");

		//if (true)
		//	return;

		byte[] bytes = new byte[0];
		int size = -1;
		int tailBytes = -1;

		for (int i = 0; i < LargeStrings.ALL_SEGS.length; i++) {
			String seg = LargeStrings.ALL_SEGS[i];
			byte[] chunkBytes = Base64.getDecoder().decode(seg);

			System.out.println("MD5 of chunk " + (i + 1) + " is: " + DigestUtils.md5Hex(seg).toUpperCase());

			if (i == 0) {
				size = byteArrayToInt(firstNBytes(chunkBytes, 4));
				chunkBytes = lastNBytes(chunkBytes, 1020);
				tailBytes = (size + 4) % 1024;
			}

			if (i == LargeStrings.ALL_SEGS.length - 1) {
				chunkBytes = firstNBytes(chunkBytes, tailBytes);
			}

			bytes = Bytes.concat(bytes, chunkBytes);
		}

		if (size < 0)
			throw new RuntimeException("Improper byte size of target: " + size);

		System.out.println("Writing decoded image...");
		Files.write(Paths.get("./decoded_printed_large_test_image.jpg"), bytes);
		System.out.println("Image deposited.");

		System.out.println("Hash of original: " + DigestUtils.md5Hex(Files.readAllBytes(Paths.get("./testimage.jpg"))).toUpperCase());
		System.out.println("Hash of decoded:  " + DigestUtils.md5Hex(Files.readAllBytes(Paths.get("./decoded_test_image.jpg"))).toUpperCase());
		System.out.println("Hash of printed:  " + DigestUtils.md5Hex(Files.readAllBytes(Paths.get("./decoded_printed_test_image.jpg"))).toUpperCase());

		System.out.println("Hash of large original: " + DigestUtils.md5Hex(Files.readAllBytes(Paths.get("./testimage_large.jpg"))).toUpperCase());
		System.out.println("Hash of large printed:  " + DigestUtils.md5Hex(Files.readAllBytes(Paths.get("./decoded_printed_large_test_image.jpg"))).toUpperCase());
		//		int num = Integer.MIN_VALUE;
		//		System.out.println("Num: " + num);
		//
		//		byte[] bytes = intToByteArray(num);
		//
		//		for (byte b : bytes) {
		//			System.out.println("Byte: " + b);
		//		}
		//
		//		System.out.println("Decoded: " + byteArrayToInt(bytes));
	}

	public static byte[] firstNBytes(byte[] input, int n) {
		if (input == null)
			throw new IllegalArgumentException("Input array cannot be null");
		else if (input.length < n)
			throw new IllegalArgumentException("Input array is shorter than " + n + " bytes");

		return Arrays.copyOfRange(input, 0, n);
	}

	public static byte[] lastNBytes(byte[] input, int n) {
		if (input == null)
			throw new IllegalArgumentException("Input array cannot be null");
		else if (input.length < n)
			throw new IllegalArgumentException("Input array is shorter than " + n + " bytes");

		return Arrays.copyOfRange(input, input.length - n, input.length);
	}

	public static byte[] intToByteArray(int value) {
		byte[] bytes = new byte[4];
		bytes[0] = (byte) ((value >> 24) & 0xFF); // Most significant byte
		bytes[1] = (byte) ((value >> 16) & 0xFF);
		bytes[2] = (byte) ((value >> 8) & 0xFF);
		bytes[3] = (byte) (value & 0xFF);         // Least significant byte
		return bytes;
	}

	public static int byteArrayToInt(byte... bytes) {
		if (bytes == null || bytes.length != 4)
			throw new IllegalArgumentException("Byte array must have length 4");

		return  ((bytes[0] & 0xFF) << 24) |
				((bytes[1] & 0xFF) << 16) |
				((bytes[2] & 0xFF) << 8)  |
				(bytes[3] & 0xFF);
	}

	public static byte[] longToByteArray(long value) {
		byte[] bytes = new byte[8];
		bytes[0] = (byte) ((value >> 56) & 0xFF); // Most significant byte
		bytes[1] = (byte) ((value >> 48) & 0xFF);
		bytes[2] = (byte) ((value >> 40) & 0xFF);
		bytes[3] = (byte) ((value >> 32) & 0xFF);
		bytes[4] = (byte) ((value >> 24) & 0xFF);
		bytes[5] = (byte) ((value >> 16) & 0xFF);
		bytes[6] = (byte) ((value >> 8) & 0xFF);
		bytes[7] = (byte) (value & 0xFF);         // Least significant byte
		return bytes;
	}

	public static long byteArrayToLong(byte... bytes) {
		if (bytes == null || bytes.length != 8)
			throw new IllegalArgumentException("Byte array must have length 8");

		return  ((long)(bytes[0] & 0xFF) << 56) |
				((long)(bytes[1] & 0xFF) << 48) |
				((long)(bytes[2] & 0xFF) << 40) |
				((long)(bytes[3] & 0xFF) << 32) |
				((long)(bytes[4] & 0xFF) << 24) |
				((long)(bytes[5] & 0xFF) << 16) |
				((long)(bytes[6] & 0xFF) << 8)  |
				(bytes[7] & 0xFF);
	}

	public static List<DataBlock> parseFile(Path file) throws IOException {
		System.out.println("Parsing file: " + file);

		byte[] bytes = Files.readAllBytes(file);
		int size = bytes.length;

		if (size < 8)
			throw new IllegalArgumentException("File size should be at least 8 bytes: " + size);
		else if (size >= Integer.MAX_VALUE)
			throw new IllegalArgumentException("File size should be at most 2147483646 bytes:"  + size);


		long rngSeed = byteArrayToLong(
				bytes[0], bytes[1], bytes[2], bytes[3],
				bytes[4], bytes[5], bytes[6], bytes[7]
				) * 13L ^ 447300174271L;

		System.out.println("Padding RNG seed: " + rngSeed);

		bytes = Bytes.concat(intToByteArray(size), bytes);

		List<byte[]> chunks = splitIntoChunks(bytes, 1024, new Random(rngSeed));
		ImmutableList.Builder<DataBlock> blocks = ImmutableList.builder();

		for (int i = 0; i < chunks.size(); i++) {
			byte[] chunk = chunks.get(i);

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

		System.out.println("Parsing successful.");
		return blocks.build();
	}

	public static List<byte[]> splitIntoChunks(byte[] input, int chunkSize, Random random) {
		List<Byte> byteList = Bytes.asList(input);

		List<List<Byte>> partitions = Lists.partition(byteList, chunkSize);
		ImmutableList.Builder<byte[]> result = ImmutableList.builderWithExpectedSize(partitions.size());

		for (List<Byte> part : partitions) {
			byte[] chunk = new byte[chunkSize]; // zero-padded

			for (int i = 0; i < chunk.length; i++) {
				if (i < part.size()) {
					chunk[i] = part.get(i).byteValue();
				} else {
					byte[] randomBytes = new byte[1];
					random.nextBytes(randomBytes);
					chunk[i] = randomBytes[0];
				}
			}

			result.add(chunk);
		}

		return result.build();
	}

	public static void writeImage(Path file, List<DataBlock> blocks, int startIndex, int totalBlocks) throws IOException {
		if (blocks.size() > 6)
			throw new IllegalArgumentException("Too many blocks: " + blocks.size());

		System.out.println("Saving QR backup to: " + file);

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

		ImageIO.write(image, "png", file.toFile());

		System.out.println("QR backup saved succesfully.");
	}

}
