package com.aizistral.qrbackup;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Objects;
import java.util.Random;

import javax.imageio.ImageIO;

import org.apache.commons.codec.digest.DigestUtils;

import io.nayuki.qrcodegen.QrCode;
import io.nayuki.qrcodegen.QrCode.Ecc;

public class Main {

	public static void main(String... args) throws Exception {
		System.out.println("Hello World!");

		Path encodedImg = Paths.get("./encoded.jpg");
		String decodedText = "/9j/4AAQSkZJRgABAQEASABIAAD/4QBmRXhpZgAATU0AKgAAAAgABAEaAAUAAAABAAAAPgEbAAUAAAABAAAARgEoAAMAAAABAAIAAAExAAIAAAAQAAAATgAAAAAAAABIAAAAAQAAAEgAAAABUGFpbnQuTkVUIDUuMS44AP/bAEMAEAsMDgwKEA4NDhIREBMYKBoYFhYYMSMlHSg6Mz08OTM4N0BIXE5ARFdFNzhQbVFXX2JnaGc+TXF5cGR4XGVnY//bAEMBERISGBUYLxoaL2NCOEJjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY2NjY//AABEIAB4AHgMBEgACEQEDEQH/xAAfAAABBQEBAQEBAQAAAAAAAAAAAQIDBAUGBwgJCgv/xAC1EAACAQMDAgQDBQUEBAAAAX0BAgMABBEFEiExQQYTUWEHInEUMoGRoQgjQrHBFVLR8CQzYnKCCQoWFxgZGiUmJygpKjQ1Njc4OTpDREVGR0hJSlNUVVZXWFlaY2RlZmdoaWpzdHV2d3h5eoOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4eLj5OXm5+jp6vHy8/T19vf4+fr/xAAfAQADAQEBAQEBAQEBAAAAAAAAAQIDBAUGBwgJCgv/xAC1EQACAQIEBAMEBwUEBAABAncAAQIDEQQFITEGEkFRB2FxEyIygQgUQpGhscEJIzNS8BVictEKFiQ04SXxFxgZGiYnKCkqNTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqCg4SFhoeIiYqSk5SVlpeYmZqio6Slpqeoqaqys7S1tre4ubrCw8TFxsfIycrS09TV1tfY2dri4+Tl5ufo6ery8/T19vf4+fr/2gAMAwEAAhEDEQA/AOkdyMgdqoXe4XIbJCg8nGSPfFbM2hFJJ2LIb5juLfWiG48hgktvNIXXKgJkYHXk1DZq2kVNRc7EIYgK4I5qbVLcdAfk3Lx9T0oumrDi1ukTadK0tmhb7wyv5HiodKieETIzZXdlfyq43tZmFaKTuupZlRVkSYjO08j1qK+d0gcg4wp/lQ9dAp/gX/tUa/fK5/hUHkj6dq5WGcxTySRrnjbhznt69vwrJpdzRU5WvY271yp2yDBcblBPcHP69Kq3Nuktr825pZQCHz39/ar5EZKbuS+eUCyRKGDD8x2qG1s5YrdYvtLptJLNH1J/HtVbF1HeKuf/2Q==";
		Path decodedImg = Paths.get("./decoded.jpg");

		//byte[] bytes = Base64.getDecoder().decode(decodedText);
		//Files.write(decodedImg, bytes);
		//System.out.println("Saved decoded image.");

		String encodedMD5 = getMD5(encodedImg);
		String decodedMD5 = getMD5(decodedImg);

		System.out.println("Encoded MD5: " + encodedMD5);
		System.out.println("Decoded MD5: " + decodedMD5);

		//if (true)
		//	return;

		//QrCode code = generateQrCode("Lol this worked it would appear!");
		//BufferedImage img = toImage(code, 4, 10);
		QrCode code = generateQrCode(encodedImg);

		System.out.println("Generated QR code:");
		System.out.println("Version:" + code.version);

		for (int y = 0; y < code.size; y++) {
			for (int x = 0; x < code.size; x++) {
				//System.out.print(code.getModule(x, y) ? "■" : " ");
			}

			//System.out.println();
		}

		BufferedImage img = addText(code, "Encoded!", "Image!");

		ImageIO.write(img, "png", new File("qr-code-random.png"));
		System.out.println("Saved to file.");
	}

	private static String getMD5(Path file) throws Exception {
		byte[] bytes = Files.readAllBytes(file);
		System.out.println("Size of '" + file + "' is: " + bytes.length);
		return DigestUtils.md5Hex(bytes).toUpperCase();
	}

	public static BufferedImage addText(QrCode code, String topText, String bottomText) throws Exception {
		int matrixWidth = code.size;
		int matrixHeight = code.size;

		BufferedImage image = new BufferedImage(matrixWidth, matrixHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, matrixWidth, matrixHeight);
		graphics.setColor(Color.BLACK);

		for (int i = 0; i < matrixWidth; i++) {
			for (int j = 0; j < matrixHeight; j++) {
				if (code.getModule(i, j)) {
					graphics.fillRect(i, j, 1, 1);
				}
			}
		}

		FontMetrics fontMetrics = graphics.getFontMetrics();
		int topTextWidth = fontMetrics.stringWidth(topText) + 2;
		int bottomTextWidth = fontMetrics.stringWidth(bottomText) + 2;
		int finalWidth = Math.max(matrixWidth, Math.max(topTextWidth, bottomTextWidth)) + 1;
		int finalHeight = matrixHeight + fontMetrics.getHeight() + fontMetrics.getAscent() + 1;

		BufferedImage finalImage = new BufferedImage(finalWidth, finalHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D finalGraphics = finalImage.createGraphics();
		finalGraphics.setColor(Color.WHITE);
		finalGraphics.fillRect(0, 0, finalWidth, finalHeight);
		finalGraphics.setColor(Color.BLACK);

		finalGraphics.drawImage(image, (finalWidth - matrixWidth) / 2, fontMetrics.getAscent() + 2, null);
		finalGraphics.drawString(topText, (finalWidth - topTextWidth) / 2, fontMetrics.getAscent());
		finalGraphics.drawString(bottomText, (finalWidth - bottomTextWidth) / 2, finalHeight - fontMetrics.getDescent());

		return finalImage;
	}

	public static QrCode generateQrCode(Path file) throws Exception {
		//byte[] bytes = Files.readAllBytes(file);

		byte[] bytes = new byte[1024];
		new Random().nextBytes(bytes);

		String str = Base64.getEncoder().encodeToString(bytes);

		return QrCode.encodeText(str, Ecc.MEDIUM);
		//return QrCode.encodeBinary(bytes, Ecc.MEDIUM);
		//return QrCode.encodeBinary(barcodeText.getBytes(StandardCharsets.UTF_8), Ecc.MEDIUM);
		//return QrCode.encodeText(barcodeText, QrCode.Ecc.MEDIUM);
	}


	public static QrCode generateQrCode(String barcodeText) throws Exception {
		byte[] bytes = new byte[1024];
		new Random().nextBytes(bytes);

		String str = Base64.getEncoder().encodeToString(bytes);

		return QrCode.encodeText(str, Ecc.MEDIUM);
		//return QrCode.encodeBinary(bytes, Ecc.MEDIUM);
		//return QrCode.encodeBinary(barcodeText.getBytes(StandardCharsets.UTF_8), Ecc.MEDIUM);
		//return QrCode.encodeText(barcodeText, QrCode.Ecc.MEDIUM);
	}

	public static BufferedImage generateQrCodeImage(String barcodeText) throws Exception {
		QrCode qrCode = QrCode.encodeText(barcodeText, QrCode.Ecc.MEDIUM);
		BufferedImage img = toImage(qrCode, 4, 10);
		return img;
	}

	public static BufferedImage toImage(QrCode qr, int scale, int border) {
		return toImage(qr, scale, border, 0xFFFFFF, 0x000000);
	}

	public static BufferedImage toImage(QrCode qr, int scale, int border, int lightColor, int darkColor) {
		Objects.requireNonNull(qr);

		if (scale <= 0 || border < 0)
			throw new IllegalArgumentException("Value out of range");

		if (border > Integer.MAX_VALUE / 2 || qr.size + border * 2L > Integer.MAX_VALUE / scale)
			throw new IllegalArgumentException("Scale or border too large");

		BufferedImage result = new BufferedImage(
				(qr.size + border * 2) * scale,
				(qr.size + border * 2) * scale,
				BufferedImage.TYPE_INT_RGB
				);

		for (int y = 0; y < result.getHeight(); y++) {
			for (int x = 0; x < result.getWidth(); x++) {
				boolean color = qr.getModule(x / scale - border, y / scale - border);
				result.setRGB(x, y, color ? darkColor : lightColor);
			}
		}

		return result;
	}

}
