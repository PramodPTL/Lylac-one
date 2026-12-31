package com.lylac.erp.gst.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.lylac.erp.gst.application.GstReportService.Amounts;
import com.lylac.erp.gst.application.GstReportService.DocumentsIssued;
import com.lylac.erp.gst.application.GstReportService.Utilisation;

/** GST fix plan phase 7: the order of using credit (G4), the documents-issued table and unit codes (G3). */
class GstReturnRulesTest {

	@Test
	void igstCreditIsUsedFirstAndCoversTheHeadWhoseOwnCreditFallsShort() {
		// liability IGST 100, CGST 50, SGST 50; credit IGST 150, CGST 0, SGST 20
		GstReportService.Payment p = GstReportService.pay(amounts("50", "50", "100"), amounts("0", "20", "150"));
		Utilisation igst = p.rows().get(0), cgst = p.rows().get(1), sgst = p.rows().get(2);
		money("100", igst.fromIgst());
		money("50", cgst.fromIgst());
		money("0", sgst.fromIgst());
		money("20", sgst.fromSgst());
		money("30", p.cash().sgst());
		money("0", p.cash().cgst());
		money("0", p.left().igst());
	}

	@Test
	void cgstCreditNeverPaysSgstButPaysIgstAfterIgstCreditIsGone() {
		// liability IGST 40, CGST 10, SGST 30; credit CGST 60 only
		GstReportService.Payment p = GstReportService.pay(amounts("10", "30", "40"), amounts("60", "0", "0"));
		money("10", p.rows().get(1).fromCgst());
		money("40", p.rows().get(0).fromCgst());
		money("0", p.rows().get(2).fromCgst());
		money("30", p.cash().sgst());
		money("10", p.left().cgst());
	}

	@Test
	void creditBelowZeroAddsToThatHeadsTax() {
		// more credit reversed than taken: the shortfall is paid
		GstReportService.Payment p = GstReportService.pay(amounts("10", "10", "0"), amounts("-4", "0", "0"));
		money("14", p.cash().cgst());
	}

	@Test
	void documentsIssuedCountsTheRangeAndTheNumbersNeverIssued() {
		List<DocumentsIssued> d = GstReportService.issued(List.of(new String[] { "INVOICE", "JP1/SI26/000001" },
				new String[] { "INVOICE", "JP1/SI26/000002" }, new String[] { "INVOICE", "JP1/SI26/000004" },
				new String[] { "CREDIT_NOTE", "JP1/CN26/000001" }));
		DocumentsIssued inv = d.stream().filter(x -> x.series().equals("JP1/SI26/")).findFirst().orElseThrow();
		assertEquals("JP1/SI26/000001", inv.fromNumber());
		assertEquals("JP1/SI26/000004", inv.toNumber());
		assertEquals(4, inv.total());
		assertEquals(1, inv.cancelled());
		assertEquals(3, inv.issued());
		assertEquals(2, d.size());
	}

	@Test
	void unitCodes() {
		// one list, UnitCode (units plan, phase 6; ADR 0055), to be confirmed by a CA
		assertEquals("OTH", GstReportService.uqc("UNIT", 1));
		assertEquals("TBS", GstReportService.uqc("tablet", 1));
		assertEquals("NOS", GstReportService.uqc("STRIP", 1));
		assertEquals("BTL", GstReportService.uqc("BOTTLE", 1));
		assertEquals("OTH", GstReportService.uqc("LITRE", 1), "a name not on the list");
		assertEquals("NA", GstReportService.uqc(null, 0));
		assertNull(GstReportService.uqc(null, 2), "a line with no recorded unit has no code and is reviewed");
	}

	private static Amounts amounts(String cgst, String sgst, String igst) {
		return new Amounts(BigDecimal.ZERO, new BigDecimal(cgst), new BigDecimal(sgst), new BigDecimal(igst), BigDecimal.ZERO);
	}

	private static void money(String expected, BigDecimal actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
	}
}
