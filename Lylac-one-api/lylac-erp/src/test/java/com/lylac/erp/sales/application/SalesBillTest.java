package com.lylac.erp.sales.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.lylac.erp.catalog.application.CatalogService.BillLabel;
import com.lylac.erp.documents.application.DocumentContent;
import com.lylac.erp.documents.application.DocumentContent.Bill;
import com.lylac.erp.documents.application.DocumentPdf;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesPayment;

/** The words, sums and A4 layout of the customer's bill. */
class SalesBillTest {

	private static final SalesBill.Store STORE = new SalesBill.Store("Demo Medical Store", "Demo Healthcare LLP",
			"12 Station Road, Jodhpur - 342001", "9800000000", null, "RJ-20B-1, RJ-21B-2", "12345678901234",
			"https://lylac.example/demo-medical");
	private static final Map<Long, BillLabel> LABELS = Map.of(1L, new BillLabel("Zydus Healthcare", null), 2L,
			new BillLabel(null, "100 ml"));

	@Test
	void mrpAndPriceAreForThePackingBesideThem() {
		SalesInvoice inv = invoice(line(1, 60, "TABLET", "STRIP", 30, "2.684", "136.88", "5"),
				line(1, 5, "TABLET", "STRIP", 30, "2.684", "13.42", "5"), line(2, 2, "BOTTLE", null, 1, "95.50", "171.90", "5"));
		Bill bill = bill(inv, true);

		List<String> strips = bill.rows().get(0);
		assertEquals(List.of("ZYDUS", "30049099", "30 tablet"), strips.subList(2, 5));
		assertEquals(List.of("80.52", "2 STRIP", "15.00%", "68.44", "5%", "136.88"), strips.subList(7, 13));
		List<String> loose = bill.rows().get(1);
		assertEquals("1 tablet", loose.get(4));
		assertEquals(List.of("2.68", "5 TABLET", "0.00%", "2.68", "5%", "13.42"), loose.subList(7, 13));
		assertEquals("100 ml", bill.rows().get(2).get(4));

		// 161.04 + 13.42 + 191.00 at MRP, for 322.20
		assertEquals("2", value(bill.counts(), "Total Item(s)"));
		assertEquals("365.46", value(bill.counts(), "Total MRP"));
		assertEquals("Rs. 43.26", value(bill.net(), "Total Saving"));
		assertEquals("322.00", bill.netPayable());
	}

	@Test
	void eachGstRateIsShownWhenTheBillHasMoreThanOne() {
		assertEquals(null, bill(invoice(line(1, 1, "TABLET", null, 1, "105", "105", "5")), true).note());
		Bill two = bill(invoice(line(1, 1, "TABLET", null, 1, "105", "105", "5"), line(2, 1, "PIECE", null, 1, "118", "118", "18")),
				true);
		assertTrue(two.note().contains("5% on 100.00 = 5.00") && two.note().contains("18% on 100.00 = 18.00"), two.note());
		assertEquals("200.00", value(two.taxes(), "Taxable"));
		assertEquals("23.00", value(two.taxes(), "Total GST"));
	}

	@Test
	void aBillOfSupplyWithoutTaxShowsNone() {
		Bill bill = bill(invoice(line(1, 1, "TABLET", null, 1, "0", "40", "0")), false);
		assertEquals(1, bill.taxes().size());
		assertEquals("40.00", value(bill.taxes(), "Value"));
		// no MRP recorded: none is printed, and nothing counts as saved
		assertEquals("-", bill.rows().get(0).get(7));
		assertFalse(bill.net().stream().anyMatch(f -> f.label().equals("Total Saving")));
	}

	@Test
	void theA4BillPrintsEverythingAndContinuesOnASecondPage() throws Exception {
		SalesInvoiceLine[] lines = new SalesInvoiceLine[60];
		for (int i = 0; i < lines.length; i++) {
			lines[i] = line(1, 30, "TABLET", "STRIP", 30, "2.684", "68.44", "5");
		}
		ByteArrayOutputStream logo = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB), "png", logo);
		DocumentContent content = new DocumentContent("s", List.of(), "TAX INVOICE", List.of(), List.of(), List.of(), 1,
				List.of(), List.of(), List.of(), List.of(), bill(invoice(lines), true));

		PdfReader pdf = new PdfReader(DocumentPdf.render(content, false, "REPRINT - COPY 1", logo.toByteArray()));
		assertTrue(pdf.getNumberOfPages() > 1);
		String first = new PdfTextExtractor(pdf).getTextFromPage(1);
		for (String s : List.of("Demo Medical Store", "Demo Healthcare LLP", "12 Station Road", "RJ-20B-1", "12345678901234", "29ABCDE1234F1ZW",
				"TAX INVOICE", "REPRINT - COPY 1", "SI/1", "Medicines", "Amlodac")) {
			assertTrue(first.contains(s), s + " in " + first);
		}
		String last = new PdfTextExtractor(pdf).getTextFromPage(pdf.getNumberOfPages());
		assertTrue(last.contains("Net Payable") && last.contains("Total GST"), last);
	}

	@Test
	void theRollSaysTheSameOnOnePageAsLongAsTheBill() throws Exception {
		float[] heights = new float[2];
		for (int lines : new int[] { 1, 40 }) {
			SalesInvoiceLine[] sold = new SalesInvoiceLine[lines];
			for (int i = 0; i < lines; i++) {
				sold[i] = line(1, 60, "TABLET", "STRIP", 30, "2.684", "136.88", "5");
			}
			DocumentContent content = new DocumentContent("s", List.of(), "TAX INVOICE", List.of(), List.of(), List.of(), 1,
					List.of(), List.of(), List.of(), List.of(), bill(invoice(sold), true));
			PdfReader pdf = new PdfReader(DocumentPdf.render(content, true, "REPRINT - COPY 1", null));
			assertEquals(1, pdf.getNumberOfPages());
			heights[lines == 1 ? 0 : 1] = pdf.getPageSize(1).getHeight();
			String text = new PdfTextExtractor(pdf).getTextFromPage(1);
			for (String s : List.of("Demo Medical Store", "RJ-20B-1", "12345678901234", "REPRINT - COPY 1", "Amlodac", "2 STRIP",
					"80.52", "15.00%", "68.44", "Total GST", "Net Payable", "Total Saving", "Scan to Reorder")) {
				assertTrue(text.contains(s), s + " in " + text);
			}
		}
		assertTrue(heights[0] < 700 && heights[1] > heights[0], heights[0] + ", " + heights[1]);
	}

	@Test
	void aCreditNoteOnTheRollHasNoBlankPaperEither() throws Exception {
		DocumentContent note = new DocumentContent("Demo", List.of("GSTIN"), "CREDIT NOTE", List.of(), List.of("#", "Item", "Qty"),
				List.of(1f, 3f, 1f), 2, List.of(1, 2), List.of(List.of("1", "Amlodac", "2")),
				List.of(DocumentContent.Field.of("Total", "5.00")), List.of("Thank you"));
		PdfReader pdf = new PdfReader(DocumentPdf.render(note, true, null));
		assertEquals(1, pdf.getNumberOfPages());
		assertTrue(pdf.getPageSize(1).getHeight() < 250, String.valueOf(pdf.getPageSize(1).getHeight()));
		assertTrue(new PdfTextExtractor(pdf).getTextFromPage(1).contains("Thank you"));
	}

	@Test
	void theQrCodeOpensTheStoresPage() {
		assertEquals("https://lylac.example/demo-medical", bill(invoice(line(1, 1, "TABLET", null, 1, "5", "5", "5")), true)
				.reorderUrl());
		assertEquals("https://lylac.example/demo", SalesBill.reorderUrl(" https://lylac.example/ ", "demo"));
		assertEquals(null, SalesBill.reorderUrl("", "demo"));
		assertEquals(null, SalesBill.reorderUrl("javascript:alert(1)", "demo"));
		assertEquals(null, SalesBill.reorderUrl("https://lylac.example", null));
	}

	// ---- helpers ----

	private static Bill bill(SalesInvoice inv, boolean taxed) {
		return SalesBill.of(inv, STORE, "29ABCDE1234F1ZW", taxed, new SalesBill.People("Walk-in customer", null, null, "Asha"),
				LABELS, List.of("Terms"));
	}

	private static String value(List<DocumentContent.Field> fields, String label) {
		return fields.stream().filter(f -> f.label().equals(label)).findFirst().orElseThrow().value();
	}

	private static SalesInvoice invoice(SalesInvoiceLine... lines) {
		SalesInvoice inv = new SalesInvoice();
		inv.setNumber("SI/1");
		inv.setInvoiceDate(LocalDate.of(2027, 1, 2));
		BigDecimal sum = BigDecimal.ZERO;
		for (SalesInvoiceLine l : lines) {
			inv.addLine(l);
			sum = sum.add(l.getTax().total());
		}
		BigDecimal rupees = sum.setScale(0, RoundingMode.HALF_UP);
		inv.setRoundOff(rupees.subtract(sum));
		inv.setGrandTotal(rupees);
		SalesPayment p = new SalesPayment();
		p.setMethod("CASH");
		p.setAmount(rupees);
		inv.addPayment(p);
		return inv;
	}

	/** @param total what the line costs, GST included; {@code mrp} is for one base unit */
	private static SalesInvoiceLine line(long product, int quantity, String baseUnit, String soldUnit, int factor, String mrp,
			String total, String rate) {
		SalesInvoiceLine l = new SalesInvoiceLine();
		l.setProductId(product);
		l.setProductName("Amlodac");
		l.setBatchNo("B1");
		l.setExpiryDate(LocalDate.of(2029, 7, 31));
		l.setQuantity(quantity);
		l.setBaseUnit(baseUnit);
		l.setSoldUnit(soldUnit);
		l.setSoldFactor(factor);
		l.setMrp(new BigDecimal(mrp));
		BigDecimal all = new BigDecimal(total);
		BigDecimal value = all.multiply(BigDecimal.valueOf(100)).divide(new BigDecimal(rate).add(BigDecimal.valueOf(100)), 2,
				RoundingMode.HALF_UP);
		BigDecimal half = all.subtract(value).divide(BigDecimal.valueOf(2), 2, RoundingMode.DOWN);
		l.setTax(new TaxSnapshot("30049099", value, new BigDecimal(rate), half, all.subtract(value).subtract(half),
				BigDecimal.ZERO, BigDecimal.ZERO, "TAXABLE"));
		return l;
	}
}
