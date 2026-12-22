package com.lylac.erp.documents.application;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;

import com.lylac.erp.common.error.ErpException;

/** Checks an uploaded file by its first bytes, not by the name or type the browser sent. */
public final class FileCheck {

	public static final int MAX_BYTES = 5 * 1024 * 1024;
	public static final Set<String> TYPES = Set.of("application/pdf", "image/jpeg", "image/png");

	private FileCheck() {
	}

	/** Returns the content type the bytes really are, or throws when the file is not allowed. */
	public static String check(String fileName, byte[] content) {
		if (fileName == null || fileName.isBlank() || fileName.length() > 200) {
			throw ErpException.invalid("A file needs a name of up to 200 characters");
		}
		if (content == null || content.length == 0) {
			throw ErpException.invalid("The file is empty");
		}
		if (content.length > MAX_BYTES) {
			throw ErpException.invalid("The file is larger than 5 MB");
		}
		if (starts(content, 0x25, 0x50, 0x44, 0x46)) {
			return "application/pdf";
		}
		if (starts(content, 0xFF, 0xD8, 0xFF)) {
			return "image/jpeg";
		}
		if (starts(content, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
			return "image/png";
		}
		throw ErpException.invalid("The file must be a PDF, JPEG or PNG file");
	}

	private static boolean starts(byte[] b, int... magic) {
		if (b.length < magic.length) {
			return false;
		}
		for (int i = 0; i < magic.length; i++) {
			if ((b[i] & 0xFF) != magic[i]) {
				return false;
			}
		}
		return true;
	}

	public static String sha256(byte[] content) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
