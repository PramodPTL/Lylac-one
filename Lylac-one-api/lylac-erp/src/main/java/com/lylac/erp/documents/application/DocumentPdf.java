package com.lylac.erp.documents.application;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

/** Lays out {@link DocumentContent} as a PDF, on A4 or on an 80 mm thermal roll (OpenPDF, decision D15). */
public final class DocumentPdf {

	private DocumentPdf() {
	}

	/** @param stamp a line printed above the title, such as "REPRINT 2"; null for the original */
	public static byte[] render(DocumentContent c, boolean thermal, String stamp) {
		return render(c, thermal, stamp, null);
	}

	/** @param logo the store's logo for a customer's bill; null prints none */
	public static byte[] render(DocumentContent c, boolean thermal, String stamp, byte[] logo) {
		if (c.bill() != null) {
			return thermal ? RollPdf.render(c.title(), c.bill(), stamp, logo) : BillPdf.render(c.title(), c.bill(), stamp, logo);
		}
		if (!thermal) {
			return layOut(c, false, stamp, PageSize.A4, new float[1]);
		}
		// laid out once to see how long it is, then on a page of that length, so no blank paper follows it
		float[] end = new float[1];
		layOut(c, true, stamp, new Rectangle(RollPdf.WIDTH, RollPdf.LONGEST), end);
		return layOut(c, true, stamp, new Rectangle(RollPdf.WIDTH, RollPdf.LONGEST - end[0] + 32), end);
	}

	/** @param end is given where the last line ended, from the bottom of its page */
	private static byte[] layOut(DocumentContent c, boolean thermal, String stamp, Rectangle page, float[] end) {
		float margin = thermal ? 8 : 36;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Document doc = new Document(page, margin, margin, margin, margin);
		PdfWriter writer = PdfWriter.getInstance(doc, out);
		doc.open();
		float base = thermal ? 7 : 9;
		Font normal = FontFactory.getFont(FontFactory.HELVETICA, base);
		Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, base);
		Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, base + 4);

		if (stamp != null) {
			center(doc, stamp, bold);
		}
		center(doc, c.seller(), title);
		for (String s : nz(c.sellerLines())) {
			center(doc, s, normal);
		}
		center(doc, c.title(), bold);
		doc.add(new Paragraph(" ", normal));
		for (DocumentContent.Field f : nz(c.header())) {
			doc.add(new Paragraph(f.label() + ": " + f.value(), f.strong() ? bold : normal));
		}
		doc.add(new Paragraph(" ", normal));

		List<Integer> cols = new ArrayList<>();
		if (thermal && c.compact() != null && !c.compact().isEmpty()) {
			cols.addAll(c.compact());
		} else {
			for (int i = 0; i < c.columns().size(); i++) {
				cols.add(i);
			}
		}
		float[] widths = new float[cols.size()];
		for (int i = 0; i < cols.size(); i++) {
			widths[i] = c.widths() != null && c.widths().size() > cols.get(i) ? c.widths().get(cols.get(i)) : 1f;
		}
		if (thermal) {
			widths[0] = Math.max(widths[0], 4f);
		}
		PdfPTable t = new PdfPTable(widths);
		for (int i : cols) {
			PdfPCell cell = new PdfPCell(new Phrase(c.columns().get(i), bold));
			cell.setBackgroundColor(new Color(235, 235, 235));
			t.addCell(cell);
		}
		for (List<String> row : nz(c.rows())) {
			for (int i : cols) {
				String v = i < row.size() && row.get(i) != null ? row.get(i) : "";
				PdfPCell cell = new PdfPCell(new Phrase(v, normal));
				cell.setHorizontalAlignment(i >= c.rightFrom() && i > 0 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
				t.addCell(cell);
			}
		}
		t.setWidthPercentage(100);
		doc.add(t);
		doc.add(new Paragraph(" ", normal));

		PdfPTable sum = new PdfPTable(new float[] { 3, 1.5f });
		sum.setWidthPercentage(thermal ? 100 : 45);
		sum.setHorizontalAlignment(Element.ALIGN_RIGHT);
		for (DocumentContent.Field f : nz(c.totals())) {
			PdfPCell a = new PdfPCell(new Phrase(f.label(), f.strong() ? bold : normal));
			a.setBorder(Rectangle.NO_BORDER);
			PdfPCell b = new PdfPCell(new Phrase(f.value(), f.strong() ? bold : normal));
			b.setBorder(Rectangle.NO_BORDER);
			b.setHorizontalAlignment(Element.ALIGN_RIGHT);
			sum.addCell(a);
			sum.addCell(b);
		}
		doc.add(sum);
		doc.add(new Paragraph(" ", normal));
		for (String s : nz(c.footer())) {
			center(doc, s, normal);
		}
		end[0] = writer.getVerticalPosition(true);
		doc.close();
		return out.toByteArray();
	}

	private static <T> List<T> nz(List<T> l) {
		return l == null ? List.of() : l;
	}

	private static void center(Document doc, String text, Font f) {
		Paragraph p = new Paragraph(text == null ? "" : text, f);
		p.setAlignment(Element.ALIGN_CENTER);
		doc.add(p);
	}
}
