package com.salesmanager.core.business.utils;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.exception.ServiceException;

class UploadContentPolicyTest {

	@Test
	void imagesAreAcceptedByTheirContentAndReadBackWhole() throws Exception {
		accepted("\u0089PNG\r\n\u001a\nrest", "a.png", false);
		accepted("\u00ff\u00d8\u00ff\u00e0rest", "a.JPG", false);
		accepted("\u00ff\u00d8\u00ff\u00e0rest", "a.jpeg", false);
		accepted("GIF89arest", "a.gif", false);
		accepted("RIFF0000WEBPrest", "a.webp", false);
		accepted("%PDF-1.7", "a.pdf", true);
	}

	@Test
	void everythingElseIsRefused() {
		refused("<html></html>", "a.html", true);
		refused("<html></html>", "a.png", true);
		refused("<svg/>", "a.svg", true);
		refused("GIF89arest", "a.png", true);
		refused("\u0089PNG\r\n\u001a\n", "a.html", true);
		refused("%PDF-1.7", "a.pdf", false);
		refused("", "a.png", true);
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.ISO_8859_1);
	}

	private static void accepted(String content, String name, boolean pdf) throws Exception {
		assertArrayEquals(bytes(content),
				UploadContentPolicy.requireAllowed(new ByteArrayInputStream(bytes(content)), name, pdf).readAllBytes());
	}

	private static void refused(String content, String name, boolean pdf) {
		ServiceException e = assertThrows(ServiceException.class,
				() -> UploadContentPolicy.requireAllowed(new ByteArrayInputStream(bytes(content)), name, pdf), name);
		assertEquals(ServiceException.EXCEPTION_VALIDATION, e.getExceptionType());
	}
}
