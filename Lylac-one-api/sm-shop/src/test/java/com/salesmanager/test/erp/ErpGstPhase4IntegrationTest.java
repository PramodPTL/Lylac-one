package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * GST fix plan, phase 4 (purchase entry and ITC), on PostgreSQL. The plan's "Done when": an old 12% bill for a
 * product that is now 5% is saved at 12% and claims exactly the tax printed on it. Also: the printed total check
 * (up to one rupee becomes round off, more stops receiving), the live preview, a warning when the bill's rate
 * differs from the product's, and each bill's input tax credit status.
 */
class ErpGstPhase4IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PUR = ERP + "/purchasing";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void anOld12PercentBillForANow5PercentProductClaimsExactlyThePrintedTax() {
		Pharmacy p = registered("P4OLD");
		Long product = newProduct(p, unique("p4"), 0, "30049099", 5.0);
		Long supplier = supplier(p, "Marwar Pharma", gstin("08", "AAACM4321K"), "REGULAR");

		// 10 strips at 10.00 = 100.00 taxable, 12% printed: 6.00 CGST + 6.00 SGST, 112.00 on the bill
		Map<String, Object> bill = bill(supplier, "MP/2025/88", product, 12.0, 112.00, LocalDate.of(2025, 8, 1));
		Map<String, Object> draft = post(PUR + "/invoices", p.owner(), bill);
		assertMoney("100.00", draft.get("taxableTotal"));
		assertMoney("12.00", draft.get("taxTotal"));
		assertMoney("0.00", draft.get("printedDifference"));
		Map<String, Object> line = firstLine(draft);
		assertMoney("12.00", ((Map<?, ?>) line.get("tax")).get("rate"));
		// the product is 5%: the bill says otherwise, and the screen is told so; the product stays 5%
		assertMoney("5.00", line.get("productGstRate"));
		assertEquals(Boolean.TRUE, line.get("rateDiffers"));

		Map<String, Object> received = post(PUR + "/invoices/" + id(draft) + "/receive", p.owner(), null);
		assertEquals("RECEIVED", received.get("status"));
		assertEquals("PENDING", received.get("itcStatus"), "credit waits for the supplier's return");
		// the books claim exactly the printed tax
		Map<String, Long> code = accountIds(p);
		assertMoney("6.00", balance(p, code.get("1400")));
		assertMoney("6.00", balance(p, code.get("1410")));
		assertMoney("100.00", balance(p, code.get("1300")));
		// the product keeps its own 5%
		assertMoney("5.00", jdbc.queryForObject("select gst_rate from lylac_storefront.pharmacy_product where product_id = ?",
				BigDecimal.class, product));
	}

	@Test
	void theLinesMustComeWithinARupeeOfThePrintedTotal() {
		Pharmacy p = registered("P4TOT");
		Long product = newProduct(p, unique("p4t"), 0, "30049099", 12.0);
		Long supplier = supplier(p, "Ajmer Medicos", gstin("08", "AAACA4321K"), "REGULAR");

		// within a rupee: the difference is the round off and the bill can be received
		Map<String, Object> close = post(PUR + "/invoices", p.owner(), bill(supplier, "AM/1", product, null, 112.60, LocalDate.now()));
		assertMoney("0.60", close.get("roundOff"));
		assertMoney("112.60", close.get("grandTotal"));
		assertEquals("RECEIVED", post(PUR + "/invoices/" + id(close) + "/receive", p.owner(), null).get("status"));

		// more than a rupee: the draft is kept, receiving is refused until the lines agree
		Map<String, Object> off = post(PUR + "/invoices", p.owner(), bill(supplier, "AM/2", product, null, 115.00, LocalDate.now()));
		assertMoney("3.00", off.get("printedDifference"));
		ResponseEntity<String> refused = exchange(HttpMethod.POST, PUR + "/invoices/" + id(off) + "/receive", p.owner(), null,
				String.class);
		assertEquals(409, refused.getStatusCode().value(), refused.getBody());
		assertTrue(refused.getBody().contains("TOTAL_MISMATCH"), refused.getBody());
		assertEquals("DRAFT", jdbc.queryForObject("select status from lylac_erp.erp_purchase_invoice where id = ?",
				String.class, id(off)));

		// the preview works the bill out without saving it, and refuses a GST % above 40
		long before = count(p);
		Map<String, Object> preview = post(PUR + "/invoices/preview", p.owner(), bill(supplier, "AM/3", product, 5.0, 105.00,
				LocalDate.now()));
		assertMoney("5.00", preview.get("taxTotal"));
		assertMoney("105.00", preview.get("grandTotal"));
		assertNull(preview.get("id"));
		assertEquals(before, count(p));
		assertEquals(400, status(HttpMethod.POST, PUR + "/invoices/preview", p.owner(), bill(supplier, "AM/4", product, 50.0,
				150.00, LocalDate.now())));
	}

	@Test
	void creditCanBeBlockedWithAReasonAndOnlyBillsThatClaimItHaveAStatus() {
		Pharmacy p = registered("P4ITC");
		Long product = newProduct(p, unique("p4i"), 0, "30049099", 12.0);
		Long regular = supplier(p, "Pali Distributors", gstin("08", "AAACP4321K"), "REGULAR");
		Map<String, Object> bill = post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(),
				bill(regular, "PD/9", product, null, 112.00, LocalDate.now()))) + "/receive", p.owner(), null);
		assertEquals(400, status(HttpMethod.POST, PUR + "/invoices/" + id(bill) + "/itc", p.owner(), Map.of("blocked", true)));
		Map<String, Object> blocked = post(PUR + "/invoices/" + id(bill) + "/itc", p.owner(),
				Map.of("blocked", true, "reason", "Goods for the owner's own use"));
		assertEquals("BLOCKED", blocked.get("itcStatus"));
		assertEquals("Goods for the owner's own use", blocked.get("itcBlockReason"));
		Map<String, Object> back = post(PUR + "/invoices/" + id(bill) + "/itc", p.owner(), Map.of("blocked", false));
		assertEquals("PENDING", back.get("itcStatus"));
		assertNull(back.get("itcBlockReason"));

		// a composition supplier's bill claims no credit, so it has no status to change
		Long composition = supplier(p, "Sojat Composition Store", gstin("08", "AAACS4321K"), "COMPOSITION");
		Map<String, Object> none = post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(),
				bill(composition, "SCS/1", product, null, 100.00, LocalDate.now()))) + "/receive", p.owner(), null);
		assertNull(none.get("itcStatus"));
		assertEquals(409, status(HttpMethod.POST, PUR + "/invoices/" + id(none) + "/itc", p.owner(),
				Map.of("blocked", true, "reason", "x")));

		// another business can neither see nor block this bill
		Pharmacy other = registered("P4OTH");
		assertEquals(404, status(HttpMethod.POST, PUR + "/invoices/" + id(bill) + "/itc", other.owner(),
				Map.of("blocked", true, "reason", "Not mine")));
		assertEquals("PENDING", jdbc.queryForObject("select itc_status from lylac_erp.erp_purchase_invoice where id = ?",
				String.class, id(bill)));
	}

	// ---- helpers ----

	private Pharmacy registered(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long supplier(Pharmacy p, String name, String gstin, String type) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin);
		s.put("gstType", type);
		s.put("phone", "9829000000");
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return ((Number) post(PUR + "/suppliers", p.owner(), s).get("id")).longValue();
	}

	private static Map<String, Object> bill(Long supplier, String no, Long product, Double gstRate, double printed,
			LocalDate date) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", unique("B4"));
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 30);
		l.put("quantity", 10);
		l.put("freeQuantity", 0);
		l.put("rate", 10.00);
		l.put("discountPercent", 0);
		l.put("gstRate", gstRate);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", date.toString());
		b.put("roundOff", 0);
		b.put("printedTotal", printed);
		b.put("lines", List.of(l));
		return b;
	}

	private long count(Pharmacy p) {
		return jdbc.queryForObject("select count(*) from lylac_erp.erp_purchase_invoice where business_id = ?", Long.class,
				p.businessId());
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> firstLine(Map<String, Object> bill) {
		return ((List<Map<String, Object>>) bill.get("lines")).get(0);
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))), expected + " vs " + actual);
	}

	private Map<String, Long> accountIds(Pharmacy p) {
		Map<String, Long> out = new HashMap<>();
		for (Map<String, Object> a : getList(ERP + "/accounting/accounts", p.owner())) {
			out.put((String) a.get("code"), ((Number) a.get("id")).longValue());
		}
		return out;
	}

	private BigDecimal balance(Pharmacy p, Long account) {
		return jdbc.queryForObject("select coalesce(sum(debit - credit), 0) from lylac_erp.erp_journal_line "
				+ "where business_id = ? and account_id = ?", BigDecimal.class, p.businessId(), account);
	}
}
