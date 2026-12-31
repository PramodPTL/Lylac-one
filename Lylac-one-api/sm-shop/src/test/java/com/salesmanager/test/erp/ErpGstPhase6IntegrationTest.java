package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * GST fix plan, phase 6 (ITC reversal, gaps E1 and E2), on PostgreSQL. The plan's "Done when": writing off 10 of 100
 * units reverses 10% of that line's input tax credit, once only, even if repeated. Also: lost and stolen stock, an
 * expiry return the supplier refuses, opening stock (the credit is asked for, never guessed), a business that takes
 * no credit, and isolation between businesses.
 */
class ErpGstPhase6IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PUR = ERP + "/purchasing";
	private static final String INV = ERP + "/inventory";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void writingOff10Of100UnitsReverses10PercentOfThatLinesCreditOnceOnly() {
		Pharmacy p = pharmacy("P6TEN", "REGULAR");
		Long product = newProduct(p, unique("p6"), 0, "30049099", 12.0);
		Long supplier = supplier(p, "Marwar Pharma", gstin("08", "AAACM6321K"));
		// 100 strips at 10.00 = 1000.00, 12%: 60.00 CGST + 60.00 SGST claimed
		Long batch = receiveBill(p, supplier, "MP/6/1", product, "T100", 100);
		assertMoney("60.00", roleBalance(p, "INPUT_CGST"));

		// 10 damaged strips: 10% of the line's credit goes back
		Map<String, Object> damaged = adjustment(batch, -10, "DAMAGE");
		damaged.put("expectedOnHand", 100);
		post(INV + "/adjustments", p.owner(), damaged);
		assertMoney("54.00", roleBalance(p, "INPUT_CGST"));
		assertMoney("54.00", roleBalance(p, "INPUT_SGST"));
		List<Map<String, Object>> reversals = getList(PUR + "/itc-reversals", p.owner());
		assertEquals(1, reversals.size());
		assertEquals("DAMAGED", reversals.get(0).get("reason"));
		assertEquals(10, ((Number) reversals.get(0).get("units")).intValue());
		assertMoney("6.00", reversals.get(0).get("cgst"));
		assertMoney("6.00", reversals.get(0).get("sgst"));

		// the same request sent again is refused because stock moved, and nothing more is reversed
		assertEquals(409, status(HttpMethod.POST, INV + "/adjustments", p.owner(), damaged));
		assertMoney("54.00", roleBalance(p, "INPUT_CGST"));

		// lost and stolen stock reverse too
		post(INV + "/adjustments", p.owner(), adjustment(batch, -5, "LOST"));
		post(INV + "/adjustments", p.owner(), adjustment(batch, -5, "STOLEN"));
		assertMoney("48.00", roleBalance(p, "INPUT_CGST"));

		// the rest expires and is written off: the batch's credit is reversed in full and never more
		expire(batch);
		post(INV + "/expiry/write-off", p.owner(), Map.of("batchId", batch, "reason", "Expired on the shelf"));
		assertEquals(409, status(HttpMethod.POST, INV + "/expiry/write-off", p.owner(), Map.of("batchId", batch, "reason", "x")));
		assertMoney("0.00", roleBalance(p, "INPUT_CGST"));
		assertMoney("0.00", roleBalance(p, "INPUT_SGST"));
		assertEquals(4, getList(PUR + "/itc-reversals", p.owner()).size());
		assertMoney("120.00", jdbc.queryForObject("select sum(cgst + sgst) from lylac_erp.erp_itc_reversal where batch_id = ?",
				BigDecimal.class, batch));
		// a stock count that finds units again is not a reversal
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_itc_reversal where business_id = ? and reason"
				+ " not in ('DAMAGED', 'LOST', 'STOLEN', 'EXPIRED')", Integer.class, p.businessId()));
		assertTrialBalanceBalances(p);
	}

	@Test
	void anExpiryReturnTheSupplierRefusesGivesBackItsCredit() {
		Pharmacy p = pharmacy("P6REF", "REGULAR");
		Long product = newProduct(p, unique("p6r"), 0, "30049099", 12.0);
		Long supplier = supplier(p, "Sun Distributors", gstin("08", "AAACS6234K"));
		// 20 strips at 10.00, 12.00 + 12.00 claimed
		Long batch = receiveBill(p, supplier, "SD-6", product, "R20", 20);
		expire(batch);
		Map<String, Object> ret = post(PUR + "/expiry-returns", p.owner(), Map.of("supplierId", supplier,
				"lines", List.of(Map.of("batchId", batch, "quantity", 15))));
		Map<String, Object> refused = post(PUR + "/expiry-returns/" + id(ret) + "/reject", p.owner(), null);
		assertEquals("REJECTED", refused.get("status"));
		// 15 of 20 units: 9.00 + 9.00 reversed
		assertMoney("3.00", roleBalance(p, "INPUT_CGST"));
		assertMoney("3.00", roleBalance(p, "INPUT_SGST"));
		Map<String, Object> r = getList(PUR + "/itc-reversals", p.owner()).get(0);
		assertEquals("EXPIRY_RETURN_REFUSED", r.get("reason"));
		assertTrialBalanceBalances(p);
	}

	@Test
	void openingStockAsksForItsCreditInsteadOfGuessingIt() {
		Pharmacy p = pharmacy("P6OPN", "REGULAR");
		Long product = newProduct(p, unique("p6o"), 0, "30049099", 12.0);
		Long batch = receipt(p, product, "O1", 10);

		ResponseEntity<String> asked = exchange(HttpMethod.POST, INV + "/adjustments", p.owner(),
				new HashMap<>(Map.of("batchId", batch, "quantity", -2, "reasonCode", "DAMAGE")), String.class);
		assertEquals(409, asked.getStatusCode().value());
		assertTrue(asked.getBody().contains("ITC_NEEDED"), asked.getBody());
		assertEquals(10, onHand(batch), "nothing changes until the credit is given");

		// a negative credit is refused
		Map<String, Object> wrong = adjustment(batch, -2, "DAMAGE");
		wrong.put("openingItc", Map.of("cgst", -1, "sgst", 0, "igst", 0));
		assertEquals(400, status(HttpMethod.POST, INV + "/adjustments", p.owner(), wrong));

		// the credit given is reversed as given
		Map<String, Object> given = adjustment(batch, -2, "DAMAGE");
		given.put("openingItc", Map.of("cgst", 1.20, "sgst", 1.20, "igst", 0));
		post(INV + "/adjustments", p.owner(), given);
		assertMoney("-1.20", roleBalance(p, "INPUT_CGST"));
		Map<String, Object> r = getList(PUR + "/itc-reversals", p.owner()).get(0);
		assertEquals("OPENING", r.get("basis"));
		assertEquals(8, onHand(batch));
		assertTrialBalanceBalances(p);
	}

	@Test
	void aBusinessThatTakesNoCreditReversesNothingAndBusinessesStayApart() {
		Pharmacy composition = pharmacy("P6CMP", "COMPOSITION");
		Long product = newProduct(composition, unique("p6c"), 0, "30049099", 12.0);
		Long batch = receipt(composition, product, "C1", 10);
		// no credit is taken, so none is asked for and none reversed
		post(INV + "/adjustments", composition.owner(), new HashMap<>(Map.of("batchId", batch, "quantity", -2,
				"reasonCode", "DAMAGE")));
		assertTrue(getList(PUR + "/itc-reversals", composition.owner()).isEmpty());

		Pharmacy a = pharmacy("P6ISA", "REGULAR");
		Pharmacy b = pharmacy("P6ISB", "REGULAR");
		Long pa = newProduct(a, unique("p6a"), 0, "30049099", 12.0);
		Long ba = receiveBill(a, supplier(a, "Jodhpur Pharma", gstin("08", "AAACJ6321K")), "JP-1", pa, "A1", 10);
		post(INV + "/adjustments", a.owner(), adjustment(ba, -1, "DAMAGE"));
		assertEquals(1, getList(PUR + "/itc-reversals", a.owner()).size());
		// the other business cannot see the reversal or write off the batch
		assertTrue(getList(PUR + "/itc-reversals", b.owner()).isEmpty());
		assertEquals(404, status(HttpMethod.POST, INV + "/adjustments", b.owner(), adjustment(ba, -1, "DAMAGE")));
		assertMoney("0.00", roleBalance(b, "INPUT_CGST"));
		assertEquals(9, onHand(ba));
	}

	private Pharmacy pharmacy(String prefix, String scheme) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, scheme, "08");
		post(INV + "/activation", p.owner(), null);
		return p;
	}

	private Long supplier(Pharmacy p, String name, String gstin) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin);
		s.put("gstType", "REGULAR");
		s.put("phone", "9829000000");
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return ((Number) post(PUR + "/suppliers", p.owner(), s).get("id")).longValue();
	}

	/** Receives a bill of {@code quantity} units at 10.00 plus the product's 12% and returns the batch. */
	private Long receiveBill(Pharmacy p, Long supplier, String no, Long product, String batchNo, int quantity) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", batchNo);
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 30);
		l.put("quantity", quantity);
		l.put("freeQuantity", 0);
		l.put("rate", 10.00);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0);
		b.put("printedTotal", quantity * 11.20);
		b.put("lines", List.of(l));
		Map<String, Object> draft = post(PUR + "/invoices", p.owner(), b);
		post(PUR + "/invoices/" + id(draft) + "/receive", p.owner(), null);
		return jdbc.queryForObject("select id from lylac_erp.erp_inventory_batch where business_id = ? and batch_no = ?",
				Long.class, p.businessId(), batchNo);
	}

	/** Stock received with no purchase bill (opening stock). */
	private Long receipt(Pharmacy p, Long product, String batchNo, int quantity) {
		Map<String, Object> body = new HashMap<>(Map.of("productId", product, "batchNo", batchNo, "expiryDate",
				LocalDate.now().plusYears(1).toString(), "quantity", quantity, "purchaseCost", 10, "sellingPrice", 20, "mrp", 25));
		return ((Number) post(INV + "/receipts", p.owner(), body).get("id")).longValue();
	}

	private static Map<String, Object> adjustment(Long batch, int quantity, String reason) {
		return new HashMap<>(Map.of("batchId", batch, "quantity", quantity, "reasonCode", reason));
	}

	private void expire(Long batch) {
		jdbc.update("update lylac_erp.erp_inventory_batch set expiry_date = ? where id = ?", LocalDate.now().minusDays(1), batch);
	}

	private int onHand(Long batch) {
		return jdbc.queryForObject("select on_hand from lylac_erp.erp_inventory_balance where batch_id = ?", Integer.class,
				batch);
	}

	private BigDecimal roleBalance(Pharmacy p, String role) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ?", BigDecimal.class, p.businessId(), role);
	}

	private void assertTrialBalanceBalances(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit")))
				.compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))));
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}
}
