package com.aizistral.qrbackup;

import io.nayuki.qrcodegen.QrCode;
import lombok.Value;

@Value
public class DataBlock {
	byte[] bytes;
	String base64String;
	String md5Hash;
	QrCode qrCode;
}
