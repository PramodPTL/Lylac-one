package com.salesmanager.core.business.utils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import com.salesmanager.core.business.exception.ServiceException;

/**
 * What an upload may be (ADR 0040): PNG, JPEG, GIF or WebP, and PDF for content files only. The
 * first bytes decide, not the name or the type the caller claims, and the name's extension must say
 * the same thing, because a stored file is served with the type its name gives.
 */
public final class UploadContentPolicy {

	private static final String REFUSED = "Only PNG, JPEG, GIF and WebP images can be uploaded";
	private static final String PDF_ALSO = " (content files may also be PDF)";

	private UploadContentPolicy() {
	}

	/** The content, readable again from the start; refused content throws a validation error. */
	public static InputStream requireAllowed(InputStream content, String fileName, boolean pdfAllowed)
			throws ServiceException {
		byte[] bytes;
		try (InputStream in = content) {
			bytes = in.readAllBytes();
		} catch (IOException e) {
			throw new ServiceException(e);
		}
		String kind = kindOfContent(bytes);
		if (kind == null || !kind.equals(kindOfName(fileName)) || ("pdf".equals(kind) && !pdfAllowed)) {
			throw new ServiceException(ServiceException.EXCEPTION_VALIDATION, pdfAllowed ? REFUSED + PDF_ALSO : REFUSED);
		}
		return new ByteArrayInputStream(bytes);
	}

	private static String kindOfName(String fileName) {
		if (fileName == null) {
			return null;
		}
		String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
		return switch (extension) {
		case "png", "gif", "webp", "pdf" -> extension;
		case "jpg", "jpeg" -> "jpeg";
		default -> null;
		};
	}

	private static String kindOfContent(byte[] b) {
		if (startsWith(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
			return "png";
		}
		if (startsWith(b, 0, 0xFF, 0xD8, 0xFF)) {
			return "jpeg";
		}
		if (startsWith(b, 0, 'G', 'I', 'F', '8', '7', 'a') || startsWith(b, 0, 'G', 'I', 'F', '8', '9', 'a')) {
			return "gif";
		}
		if (startsWith(b, 0, 'R', 'I', 'F', 'F') && startsWith(b, 8, 'W', 'E', 'B', 'P')) {
			return "webp";
		}
		if (startsWith(b, 0, '%', 'P', 'D', 'F', '-')) {
			return "pdf";
		}
		return null;
	}

	private static boolean startsWith(byte[] bytes, int offset, int... expected) {
		if (bytes.length < offset + expected.length) {
			return false;
		}
		for (int i = 0; i < expected.length; i++) {
			if ((bytes[offset + i] & 0xFF) != expected[i]) {
				return false;
			}
		}
		return true;
	}
}
