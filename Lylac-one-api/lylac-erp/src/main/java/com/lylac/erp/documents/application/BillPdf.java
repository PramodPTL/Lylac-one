package com.lylac.erp.documents.application;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPTableEvent;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;

import com.lylac.erp.documents.application.DocumentContent.Bill;
import com.lylac.erp.documents.application.DocumentContent.Field;

/**
 * The customer's bill on A4: the store with its logo and licences on top, one line per medicine, and the tax, the
 * counts and the amount to pay side by side below. A bill of a few lines fills the top half of the sheet, so the
 * lower half can be cut off.
 */
final class BillPdf {

	static final List<String> COLUMNS = List.of("Sr.", "Medicines", "Manuf.", "HSN", "Packing", "Batch", "Exp", "MRP", "Qty",
			"Disc.", "D.Price", "GST", "Amount");
	private static final float[] WIDTHS = { 2.4f, 17.5f, 5.2f, 6.3f, 6.2f, 7.4f, 4.2f, 5.7f, 7.2f, 5.5f, 5.7f, 3.9f, 6.3f };
	/** From here on, columns are amounts and stand to the right. */
	private static final int RIGHT_FROM = 7;

	private static final float MARGIN = 20;
	/** Where the totals start when the lines leave room: the block then ends above the middle of the sheet. */
	private static final float TOTALS_TOP = 310;
	private static final float QR_SIDE = 58;
	private static final Color LINE = new Color(150, 150, 150);

	private static final Font NAME = bold(17);
	private static final Font HEAD = bold(10);
	private static final Font BOLD = bold(8);
	private static final Font TEXT = plain(8);
	private static final Font SMALL = plain(6.5f);
	private static final Font SMALL_BOLD = bold(6.5f);

	private BillPdf() {
	}

	static byte[] render(String title, Bill bill, String stamp, byte[] logo) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Document doc = new Document(PageSize.A4, MARGIN, MARGIN, MARGIN, MARGIN);
		PdfWriter writer = PdfWriter.getInstance(doc, out);
		doc.open();
		Image mark = image(logo);
		doc.add(top(title, bill, stamp, mark, qr(writer, bill.reorderUrl())));
		doc.add(parties(bill.parties()));
		doc.add(lines(bill.rows()));
		if (bill.note() != null) {
			PdfPTable note = table(1);
			note.addCell(pad(cell(bill.note(), SMALL), 3));
			doc.add(note);
		}
		PdfPTable totals = totals(bill);
		float y = writer.getVerticalPosition(false);
		float start = PageSize.A4.getHeight() - TOTALS_TOP;
		if (y > start) {
			watermark(writer, mark, y, start);
			PdfPTable gap = table(1);
			PdfPCell space = cell("", TEXT);
			space.setFixedHeight(y - start);
			gap.addCell(space);
			doc.add(gap);
		}
		doc.add(totals);
		doc.close();
		return out.toByteArray();
	}

	// ---------------------------------------------------------------- blocks

	private static PdfPTable top(String title, Bill bill, String stamp, Image logo, Image qr) {
		float right = qr == null ? 26 : 24;
		float code = qr == null ? 0 : 14;
		PdfPTable t = table(columns(logo == null ? 0 : 11, 100 - (logo == null ? 0 : 11) - right - code, right, code));
		if (logo != null) {
			logo.scaleToFit(54, 54);
			PdfPCell c = new PdfPCell(logo, false);
			c.setBorder(Rectangle.NO_BORDER);
			c.setVerticalAlignment(Element.ALIGN_MIDDLE);
			t.addCell(c);
		}
		PdfPTable store = table(1);
		store.addCell(pad(cell(bill.store(), NAME), 2));
		for (String line : bill.address()) {
			store.addCell(pad(cell(line, TEXT), 2));
		}
		if (!bill.ids().isEmpty()) {
			PdfPCell numbers = new PdfPCell(ids(bill.ids()));
			numbers.setBorder(Rectangle.NO_BORDER);
			store.addCell(pad(numbers, 2));
		}
		PdfPCell block = new PdfPCell(store);
		block.setBorder(Rectangle.NO_BORDER);
		block.setPaddingBottom(5);
		t.addCell(block);

		PdfPCell facts = cell(title, HEAD);
		if (stamp != null) {
			add(facts, stamp, BOLD);
		}
		for (Field f : bill.facts()) {
			add(facts, f.label() == null ? f.value() : f.label() + ": " + f.value(), BOLD);
		}
		facts.setBorder(Rectangle.LEFT);
		facts.setPaddingLeft(6);
		facts.setPaddingBottom(5);
		t.addCell(facts);
		if (qr != null) {
			t.addCell(scan(qr));
		}
		return ruled(t);
	}

	/** The QR code with its words beside it, read upwards. */
	private static PdfPCell scan(Image qr) {
		PdfPTable t = table(80, 20);
		PdfPCell code = new PdfPCell(qr, false);
		code.setBorder(Rectangle.NO_BORDER);
		code.setHorizontalAlignment(Element.ALIGN_RIGHT);
		t.addCell(pad(code, 2));
		PdfPCell words = cell("Scan to Reorder", SMALL_BOLD);
		words.setRotation(90);
		words.setHorizontalAlignment(Element.ALIGN_CENTER);
		t.addCell(pad(words, 2));
		PdfPCell c = new PdfPCell(t);
		c.setBorder(Rectangle.NO_BORDER);
		c.setVerticalAlignment(Element.ALIGN_MIDDLE);
		return c;
	}

	/** The address as a QR code drawn in lines, so it prints sharp; null when there is none or it cannot be made. */
	private static Image qr(PdfWriter writer, String url) {
		if (url == null || url.isBlank()) {
			return null;
		}
		try {
			BitMatrix dots = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0, Map.of(EncodeHintType.MARGIN, 1));
			int size = dots.getWidth();
			PdfTemplate t = writer.getDirectContent().createTemplate(size, size);
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					if (dots.get(x, y)) {
						t.rectangle(x, size - 1 - y, 1, 1);
					}
				}
			}
			t.setColorFill(Color.BLACK);
			t.fill();
			Image image = Image.getInstance(t);
			image.scaleToFit(QR_SIDE, QR_SIDE);
			return image;
		} catch (WriterException | RuntimeException e) {
			return null;
		}
	}

	/** Licence and tax numbers side by side, a label over each number. */
	private static PdfPTable ids(List<Field> ids) {
		float[] widths = new float[ids.size()];
		for (int i = 0; i < widths.length; i++) {
			// as wide as the number, so a long licence does not break the short ones
			widths[i] = Math.max(18, Math.min(34, ids.get(i).value().length() * 1.75f));
		}
		PdfPTable t = table(widths);
		for (Field f : ids) {
			PdfPCell c = cell(f.label(), SMALL);
			add(c, f.value(), SMALL_BOLD);
			c.setPadding(0);
			c.setPaddingRight(6);
			t.addCell(c);
		}
		t.completeRow();
		return t;
	}

	private static PdfPTable parties(List<Field> parties) {
		Phrase p = new Phrase();
		for (Field f : parties) {
			p.add(new Chunk(f.label() + "  ", BOLD));
			p.add(new Chunk(f.value() + "      ", TEXT));
		}
		PdfPTable t = table(1);
		PdfPCell c = new PdfPCell(p);
		c.setBorder(Rectangle.NO_BORDER);
		c.setPaddingBottom(5);
		t.addCell(c);
		return ruled(t);
	}

	private static PdfPTable lines(List<List<String>> rows) {
		PdfPTable t = table(WIDTHS);
		for (int i = 0; i < COLUMNS.size(); i++) {
			PdfPCell c = lineCell(COLUMNS.get(i), BOLD, i);
			c.setBorder(Rectangle.BOTTOM);
			t.addCell(c);
		}
		t.setHeaderRows(1);
		for (List<String> row : rows) {
			for (int i = 0; i < COLUMNS.size(); i++) {
				t.addCell(lineCell(i < row.size() && row.get(i) != null ? row.get(i) : "", TEXT, i));
			}
		}
		t.setTableEvent(new DashedRows());
		return t;
	}

	private static PdfPTable totals(Bill bill) {
		PdfPTable t = table(30, 10, 17, 17, 26);
		PdfPCell terms = cell("Terms & Conditions", BOLD);
		for (String s : bill.terms()) {
			add(terms, "-  " + s, SMALL);
		}
		t.addCell(terms);
		PdfPCell sign = cell("Sign", TEXT);
		sign.setHorizontalAlignment(Element.ALIGN_CENTER);
		sign.setVerticalAlignment(Element.ALIGN_BOTTOM);
		sign.setBorder(Rectangle.LEFT);
		t.addCell(sign);
		t.addCell(figures(bill.taxes()));
		t.addCell(figures(bill.counts()));

		PdfPTable net = new PdfPTable(new float[] { 11, 12 });
		net.addCell(cell("Net Payable", HEAD));
		net.addCell(right(cell("Rs. " + bill.netPayable(), HEAD)));
		pairs(net, bill.net(), TEXT);
		t.addCell(boxed(net));

		PdfPCell closing = cell(bill.closing(), BOLD);
		closing.setColspan(3);
		closing.setBorder(Rectangle.TOP);
		closing.setPaddingTop(4);
		t.addCell(closing);
		PdfPCell by = right(cell("Powered by Lylac-One", SMALL));
		by.setColspan(2);
		by.setBorder(Rectangle.TOP);
		by.setPaddingTop(4);
		t.addCell(by);
		t.setKeepTogether(true);
		t.setSplitRows(false);
		return ruled(t, Rectangle.TOP);
	}

	private static PdfPCell figures(List<Field> fields) {
		PdfPTable t = new PdfPTable(new float[] { 12, 9 });
		pairs(t, fields, TEXT);
		return boxed(t);
	}

	private static void pairs(PdfPTable t, List<Field> fields, Font font) {
		for (Field f : fields) {
			t.addCell(pad(cell(f.label(), f.strong() ? BOLD : font), 3));
			t.addCell(pad(right(cell(f.value(), f.strong() ? BOLD : font)), 3));
		}
	}

	/** The logo, faint, in the empty space between the lines and the totals. */
	private static void watermark(PdfWriter writer, Image logo, float top, float bottom) {
		float room = top - bottom - 20;
		if (logo == null || room < 60) {
			return;
		}
		Image mark = Image.getInstance(logo);
		mark.scaleToFit(Math.min(room, 100), Math.min(room, 100));
		mark.setAbsolutePosition((PageSize.A4.getWidth() - mark.getScaledWidth()) / 2,
				bottom + (top - bottom - mark.getScaledHeight()) / 2);
		PdfContentByte under = writer.getDirectContentUnder();
		PdfGState faint = new PdfGState();
		faint.setFillOpacity(0.18f);
		under.saveState();
		under.setGState(faint);
		under.addImage(mark);
		under.restoreState();
	}

	/** A dashed line under every medicine. */
	private static final class DashedRows implements PdfPTableEvent {

		@Override
		public void tableLayout(PdfPTable table, float[][] widths, float[] heights, int headerRows, int rowStart,
				PdfContentByte[] canvases) {
			PdfContentByte c = canvases[PdfPTable.LINECANVAS];
			c.saveState();
			c.setColorStroke(LINE);
			c.setLineWidth(0.5f);
			c.setLineDash(3, 2, 0);
			for (int i = headerRows + 1; i < heights.length; i++) {
				c.moveTo(widths[0][0], heights[i]);
				c.lineTo(widths[0][widths[0].length - 1], heights[i]);
				c.stroke();
			}
			c.restoreState();
		}
	}

	// ---------------------------------------------------------------- helpers

	private static Image image(byte[] logo) {
		try {
			return logo == null ? null : Image.getInstance(logo);
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** The widths above 0: a part that is not printed takes no room. */
	private static float[] columns(float... widths) {
		int n = 0;
		float[] out = new float[widths.length];
		for (float w : widths) {
			if (w > 0) {
				out[n++] = w;
			}
		}
		return java.util.Arrays.copyOf(out, n);
	}

	private static PdfPTable table(float... widths) {
		PdfPTable t = widths.length == 1 ? new PdfPTable(1) : new PdfPTable(widths);
		t.setWidthPercentage(100);
		return t;
	}

	private static PdfPTable ruled(PdfPTable t) {
		return ruled(t, Rectangle.BOTTOM);
	}

	/** The block in one cell with a line across the page below or above it. */
	private static PdfPTable ruled(PdfPTable t, int side) {
		PdfPTable frame = table(1);
		PdfPCell c = new PdfPCell(t);
		c.setBorder(side);
		c.setPadding(0);
		frame.addCell(c);
		frame.setKeepTogether(true);
		return frame;
	}

	private static PdfPCell boxed(PdfPTable t) {
		PdfPCell c = new PdfPCell(t);
		c.setBorder(Rectangle.LEFT);
		c.setPaddingLeft(3);
		return c;
	}

	private static PdfPCell lineCell(String text, Font font, int column) {
		PdfPCell c = new PdfPCell(new Phrase(text, font));
		c.setBorder(Rectangle.NO_BORDER);
		c.setPaddingLeft(column == 0 ? 0 : 2);
		c.setPaddingRight(column == COLUMNS.size() - 1 ? 0 : 2);
		c.setPaddingBottom(4);
		if (column >= RIGHT_FROM) {
			right(c);
		}
		return c;
	}

	/** A borderless cell that {@link #add} can put more lines in. */
	private static PdfPCell cell(String text, Font font) {
		PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, font));
		c.setBorder(Rectangle.NO_BORDER);
		c.setLeading(0, 1.25f);
		return c;
	}

	private static void add(PdfPCell c, String text, Font font) {
		Phrase p = c.getPhrase();
		p.add(new Chunk("\n" + text, font));
		c.setPhrase(p);
	}

	private static PdfPCell right(PdfPCell c) {
		c.setHorizontalAlignment(Element.ALIGN_RIGHT);
		return c;
	}

	private static PdfPCell pad(PdfPCell c, float padding) {
		c.setPadding(padding);
		return c;
	}

	private static Font bold(float size) {
		return FontFactory.getFont(FontFactory.HELVETICA_BOLD, size);
	}

	private static Font plain(float size) {
		return FontFactory.getFont(FontFactory.HELVETICA, size);
	}
}
