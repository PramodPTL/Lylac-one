package com.lylac.erp.documents.application;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.content.ContentService;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.OutputContentFile;

/** The store logos that bills print. A bill never fails for its logo: one that cannot be read is left out. */
@Component
public class StoreLogos {

	private static final Logger LOGGER = LoggerFactory.getLogger(StoreLogos.class);
	private static final int MAX_BYTES = 5 * 1024 * 1024;
	/** Enough for print at the size of the watermark; a larger file would be copied into every bill. */
	private static final int MAX_SIDE = 400;

	private final ContentService content;

	public StoreLogos(ContentService content) {
		this.content = content;
	}

	/** @param logo {@code STORE_CODE/file name}, as {@link DocumentContent.Bill#logo()} keeps it */
	public byte[] read(String logo) {
		int slash = logo == null ? -1 : logo.indexOf('/');
		if (slash < 1) {
			return null;
		}
		try {
			OutputContentFile file = content.getContentFile(logo.substring(0, slash), FileContentType.LOGO,
					logo.substring(slash + 1));
			byte[] bytes = file == null || file.getFile() == null ? null : file.getFile().toByteArray();
			return bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES ? null : printable(bytes);
		} catch (Exception e) {
			LOGGER.warn("The logo {} could not be printed: {}", logo, e.getMessage());
			return null;
		}
	}

	/** The picture as a PNG of at most {@link #MAX_SIDE} a side; null when Java cannot read it (WebP, SVG). */
	static byte[] printable(byte[] bytes) throws java.io.IOException {
		BufferedImage in = ImageIO.read(new ByteArrayInputStream(bytes));
		if (in == null) {
			return null;
		}
		double scale = Math.min(1, (double) MAX_SIDE / Math.max(in.getWidth(), in.getHeight()));
		int w = Math.max(1, (int) Math.round(in.getWidth() * scale));
		int h = Math.max(1, (int) Math.round(in.getHeight() * scale));
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(in, 0, 0, w, h, null);
		g.dispose();
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		ImageIO.write(out, "png", png);
		return png.toByteArray();
	}
}
