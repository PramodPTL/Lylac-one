package com.lylac.erp.documents.application;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import com.lylac.erp.documents.application.DocumentContent.Bill;
import com.lylac.erp.documents.application.DocumentContent.Field;

/**
 * The customer's bill on an 80 mm roll: the same words and sums as on A4 ({@link BillPdf}), one under the other. The
 * page is as long as the bill, so the printer feeds no blank paper after it.
 */
final class RollPdf {

	static final float WIDTH = 226;
	/** The longest page a PDF can have; a bill beyond it goes on to a second one. */
	static final float LONGEST = 14_400;
	private static final float MARGIN = 11;
	private static final float INSIDE = WIDTH - 2 * MARGIN;

	private static final Font NAME = bold(13);
	private static final Font NET = bold(11);
	private static final Font BOLD = bold(7.5f);
	private static final Font TEXT = plain(7.5f);
	private static final Font SMALL = plain(6.3f);

	private RollPdf() {
	}

	static byte[] render(String title, Bill bill, String stamp, byte[] logo) {
		// laid out once to see how long it is, then on a page of that length
		float[] height = { LONGEST };
		layOut(title, bill, stamp, logo, height);
		return layOut(title, bill, stamp, logo, height);
	}

	/** @param height the page's height; afterwards, the height that the bill needs */
	private static byte[] layOut(String title, Bill bill, String stamp, byte[] logo, float[] height) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Document doc = new Document(new Rectangle(WIDTH, height[0]), MARGIN, MARGIN, MARGIN, MARGIN);
		PdfWriter writer = PdfWriter.getInstance(doc, out);
		doc.open();
		PdfPTable all = BillPdf.table(1);
		all.setTotalWidth(INSIDE);
		all.setLockedWidth(true);

		store(all, bill, BillPdf.image(logo));
		rule(all);
		center(all, title, BOLD);
		if (stamp != null) {
			center(all, stamp, BOLD);
		}
		for (Field f : bill.facts()) {
			line(all, f.label() == null ? "Date" : f.label(), f.value());
		}
		for (Field f : bill.parties()) {
			line(all, sentence(f.label()), f.value());
		}
		rule(all);
		all.addCell(nested(medicines(bill.rows())));
		if (bill.note() != null) {
			all.addCell(BillPdf.pad(BillPdf.cell(bill.note(), SMALL), 2));
		}
		rule(all);
		all.addCell(nested(sums(bill.counts(), TEXT)));
		all.addCell(nested(sums(bill.taxes(), TEXT)));
		rule(all);
		all.addCell(nested(sums(List.of(new Field("Net Payable", "Rs. " + bill.netPayable(), true)), NET)));
		all.addCell(nested(sums(bill.net(), TEXT)));
		rule(all);
		for (String s : bill.terms()) {
			center(all, s, SMALL);
		}
		Image qr = BillPdf.qr(writer, bill.reorderUrl(), 76);
		if (qr != null) {
			picture(all, qr);
			center(all, "Scan to Reorder", BOLD);
		}
		center(all, bill.closing(), BOLD);
		center(all, "Powered by Lylac-One", SMALL);

		doc.add(all);
		height[0] = Math.min(LONGEST, all.getTotalHeight() + 2 * MARGIN + 1);
		doc.close();
		return out.toByteArray();
	}

	private static void store(PdfPTable all, Bill bill, Image logo) {
		if (logo != null) {
			logo.scaleToFit(90, 44);
			picture(all, logo);
		}
		center(all, bill.store(), NAME);
		for (String s : bill.address()) {
			center(all, s, TEXT);
		}
		for (Field f : bill.ids()) {
			center(all, f.label() + ": " + f.value(), SMALL);
		}
	}

	/** Each medicine on its own line, then what it is, then its numbers under the headings. */
	private static PdfPTable medicines(List<List<String>> rows) {
		PdfPTable t = BillPdf.table(26, 19, 18, 17, 20);
		for (String heading : List.of("Qty", "MRP", "Disc.", "Price", "Amount")) {
			t.addCell(number(heading, BOLD, heading.equals("Qty")));
		}
		t.setHeaderRows(1);
		for (List<String> row : rows) {
			PdfPCell name = BillPdf.cell(row.get(0) + ". " + row.get(1), BOLD);
			String about = about(row);
			if (!about.isEmpty()) {
				BillPdf.add(name, about, SMALL);
			}
			name.setColspan(5);
			name.setPadding(1.5f);
			name.setPaddingTop(3);
			t.addCell(name);
			for (int column : new int[] { 8, 7, 9, 10, 12 }) {
				t.addCell(number(row.get(column), TEXT, column == 8));
			}
		}
		return t;
	}

	/** Maker, pack, batch, expiry, HSN and GST, as far as they are known. */
	private static String about(List<String> row) {
		List<String> parts = new ArrayList<>();
		part(parts, "", row.get(2));
		part(parts, "", row.get(4));
		part(parts, "B: ", row.get(5));
		part(parts, "Exp ", row.get(6));
		part(parts, "HSN ", row.get(3));
		part(parts, "GST ", row.get(11));
		return String.join("  ", parts);
	}

	private static void part(List<String> parts, String label, String value) {
		if (value != null && !value.isBlank() && !value.equals("-")) {
			parts.add(label + value);
		}
	}

	private static PdfPTable sums(List<Field> fields, Font font) {
		PdfPTable t = BillPdf.table(1, 1);
		for (Field f : fields) {
			Font in = f.strong() && font == TEXT ? BOLD : font;
			t.addCell(BillPdf.pad(BillPdf.cell(f.label(), in), 1.2f));
			t.addCell(BillPdf.pad(BillPdf.right(BillPdf.cell(f.value(), in)), 1.2f));
		}
		return t;
	}

	/** "PATIENT NAME" as "Patient name"; a short word in capitals, such as GSTIN, stays. */
	private static String sentence(String label) {
		StringBuilder out = new StringBuilder();
		for (String word : label.split(" ")) {
			out.append(out.length() == 0 ? "" : " ").append(word.equals("GSTIN") ? word
					: out.length() == 0 ? word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT)
							: word.toLowerCase(Locale.ROOT));
		}
		return out.toString();
	}

	private static void line(PdfPTable all, String label, String value) {
		PdfPCell c = BillPdf.cell(label + ": ", TEXT);
		c.getPhrase().add(new Chunk(value, BOLD));
		all.addCell(BillPdf.pad(c, 0.8f));
	}

	private static void center(PdfPTable all, String text, Font font) {
		PdfPCell c = BillPdf.pad(BillPdf.cell(text, font), 0.8f);
		c.setHorizontalAlignment(Element.ALIGN_CENTER);
		all.addCell(c);
	}

	private static void picture(PdfPTable all, Image image) {
		PdfPCell c = new PdfPCell(image, false);
		c.setBorder(Rectangle.NO_BORDER);
		c.setHorizontalAlignment(Element.ALIGN_CENTER);
		c.setPadding(3);
		all.addCell(c);
	}

	private static PdfPCell number(String text, Font font, boolean left) {
		PdfPCell c = BillPdf.cell(text, font);
		c.setPadding(1.5f);
		return left ? c : BillPdf.right(c);
	}

	private static PdfPCell nested(PdfPTable t) {
		PdfPCell c = new PdfPCell(t);
		c.setBorder(Rectangle.NO_BORDER);
		c.setPadding(0);
		return c;
	}

	/** A dashed line across the roll. */
	private static void rule(PdfPTable all) {
		PdfPCell c = BillPdf.cell("", TEXT);
		c.setFixedHeight(8);
		c.setCellEvent(new Dashes());
		all.addCell(c);
	}

	private static final class Dashes implements PdfPCellEvent {

		@Override
		public void cellLayout(PdfPCell cell, Rectangle at, PdfContentByte[] canvases) {
			PdfContentByte c = canvases[PdfPTable.LINECANVAS];
			float y = (at.getTop() + at.getBottom()) / 2;
			c.saveState();
			c.setLineWidth(0.6f);
			c.setLineDash(3, 2, 0);
			c.moveTo(at.getLeft(), y);
			c.lineTo(at.getRight(), y);
			c.stroke();
			c.restoreState();
		}
	}

	private static Font bold(float size) {
		return FontFactory.getFont(FontFactory.HELVETICA_BOLD, size);
	}

	private static Font plain(float size) {
		return FontFactory.getFont(FontFactory.HELVETICA, size);
	}
}
