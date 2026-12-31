package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * GST fix plan, phase 8 (GSTR-2B matching for B4, and every figure opening its bills), on PostgreSQL. The plan's
 * "Done when": a pharmacist can go from the payable figure to the bill behind it, and a 2B file marks matched and
 * missing bills. Also: a near match waits for a person, a month uploaded again replaces the earlier file, credit the
 * file calls not available is not usable, and files stay inside their business.
 */
class ErpGstPhase8IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PUR = ERP + "/purchasing";
	private static final String REG = ERP + "/gst/registrations";
	private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd-MM-yyyy");

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void a2bFileMarksMatchedAndMissingBillsAndThePayableOpensTheBillBehindIt() {
		Pharmacy p = pharmacy("P8MT");
		Long registration = homeRegistration(p);
		Long product = newProduct(p, unique("p8"), 0, "30049099", 12.0);
		String gstin = gstin("08", "AAACM8321K");
		Long supplier = supplier(p, "Marwar Pharma", gstin);
		LocalDate day = LocalDate.now().withDayOfMonth(1);
		String month = day.toString().substring(0, 7);
		// three bills of 10 x 10.00 at 12%: 100.00 taxable, 12.00 tax each
		Long exact = receive(p, supplier, "MP-0001", product, day);
		Long near = receive(p, supplier, "MP-0002", product, day);
		Long missing = receive(p, supplier, "MP-0003", product, day);
		assertEquals("0.00", payableCredit(p));

		// the file: MP-0001 as in the books, MP/2 written differently, and a bill the books do not have
		String file = "{\"data\":{\"gstin\":\"" + gstin("08", "ABCDE1234F") + "\",\"docdata\":{\"b2b\":[{\"ctin\":\"" + gstin
				+ "\",\"trdnm\":\"Marwar Pharma\",\"inv\":[" + inv("MP-0001", day, "Y") + "," + inv("MP/2", day, "Y") + ","
				+ inv("MP-0009", day, "Y") + "]}]}}}";
		Map<String, Object> m = post(PUR + "/gstr2b", p.owner(), Map.of("registrationId", registration, "period", month,
				"fileName", "2b.json", "content", file));
		Map<?, ?> counts = (Map<?, ?>) m.get("counts");
		assertEquals(1, ((Number) counts.get("MATCHED")).intValue());
		assertEquals(1, ((Number) counts.get("NEAR")).intValue());
		assertEquals(1, ((Number) counts.get("NOT_IN_BOOKS")).intValue());
		assertEquals(1, ((Number) counts.get("MISSING")).intValue());
		assertEquals(missing, ((Number) ((Map<?, ?>) list(m, "missing").get(0)).get("id")).longValue());
		assertEquals("MATCHED", itc(exact));
		assertEquals(day, jdbc.queryForObject("select itc_month from lylac_erp.erp_purchase_invoice where id = ?",
				LocalDate.class, exact));
		assertEquals("PENDING", itc(near), "a near match waits for a person");
		// the payable now uses the matched bill's credit, and that figure opens the bill behind it
		assertEquals("6.00", payableCredit(p));
		Map<String, Object> report = get(ERP + "/gst/returns", p.owner());
		Map<String, Object> row = list(report, "inward").stream().filter(r -> "MATCHED".equals(r.get("status"))).findFirst()
				.orElseThrow();
		assertEquals("PURCHASE", row.get("kind"));
		Map<String, Object> bill = get(PUR + "/invoices/" + ((Number) row.get("documentId")).longValue(), p.owner());
		assertEquals("MP-0001", bill.get("supplierInvoiceNo"));
		assertEquals("MATCHED", bill.get("itcStatus"));

		// a person confirms the near match
		Map<String, Object> nearLine = list(m, "lines").stream().filter(l -> "NEAR".equals(l.get("matchStatus"))).findFirst()
				.orElseThrow();
		assertTrue(String.valueOf(nearLine.get("note")).contains("bill number MP-0002"), String.valueOf(nearLine.get("note")));
		post(PUR + "/gstr2b/lines/" + nearLine.get("id") + "/confirm", p.owner(), null);
		assertEquals("MATCHED", itc(near));
		assertEquals(409, status(HttpMethod.POST, PUR + "/gstr2b/lines/" + nearLine.get("id") + "/confirm", p.owner(), null));
		assertEquals("12.00", payableCredit(p));

		// the month again as a CSV: the earlier matches are undone, the new file's made; unavailable credit is mismatched
		String csv = "gstin,invoice_no,invoice_date,taxable,cgst,sgst,igst,cess,itc_available\n" + gstin + ",MP-0003,"
				+ day.format(DMY) + ",100.00,6.00,6.00,0,0,N\n";
		Map<String, Object> again = post(PUR + "/gstr2b", p.owner(), Map.of("registrationId", registration, "period", month,
				"fileName", "2b.csv", "content", csv));
		assertEquals(1, ((Number) again.get("lineCount")).intValue());
		assertEquals("PENDING", itc(exact));
		assertEquals("PENDING", itc(near));
		assertEquals("MISMATCHED", itc(missing));
		assertEquals("0.00", payableCredit(p));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_gstr2b_import where business_id = ?",
				Integer.class, p.businessId()));
		// the books were not touched: the input GST account still holds all three bills' credit
		assertEquals(0, new BigDecimal("18.00").compareTo(jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0)"
				+ " from lylac_erp.erp_journal_line l join lylac_erp.erp_posting_rule r on r.account_id = l.account_id"
				+ " and r.business_id = l.business_id where l.business_id = ? and r.role = 'INPUT_CGST'", BigDecimal.class,
				p.businessId())));
	}

	@Test
	void filesStayInsideTheirBusinessAndBadFilesAreRefused() {
		Pharmacy a = pharmacy("P8IA");
		Pharmacy b = pharmacy("P8IB");
		Long registration = homeRegistration(a);
		String month = LocalDate.now().toString().substring(0, 7);
		String csv = "gstin,invoice_no,invoice_date,taxable,cgst,sgst,igst\n" + gstin("08", "AAACM8321K") + ",X-1,"
				+ LocalDate.now().format(DMY) + ",100,6,6,0\n";
		Map<String, Object> m = post(PUR + "/gstr2b", a.owner(), Map.of("registrationId", registration, "period", month,
				"content", csv));
		Object line = list(m, "lines").get(0).get("id");
		assertEquals(404, status(HttpMethod.POST, PUR + "/gstr2b", b.owner(), Map.of("registrationId", registration,
				"period", month, "content", csv)));
		assertEquals(404, status(HttpMethod.GET, PUR + "/gstr2b?registrationId=" + registration + "&period=" + month,
				b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, PUR + "/gstr2b/lines/" + line + "/confirm", b.owner(), null));
		// nothing uploaded for the other business's own GSTIN
		assertNull(get(PUR + "/gstr2b?registrationId=" + homeRegistration(b) + "&period=" + month, b.owner()));
		// a file that is not 2B data, a missing column, a bad month
		assertEquals(400, status(HttpMethod.POST, PUR + "/gstr2b", a.owner(), Map.of("registrationId", registration,
				"period", month, "content", "{\"data\":{}}")));
		assertEquals(400, status(HttpMethod.POST, PUR + "/gstr2b", a.owner(), Map.of("registrationId", registration,
				"period", month, "content", "gstin,invoice_no\n1,2\n")));
		assertEquals(400, status(HttpMethod.POST, PUR + "/gstr2b", a.owner(), Map.of("registrationId", registration,
				"period", "2026-13", "content", csv)));
	}

	// ---- helpers ----

	private Pharmacy pharmacy(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long homeRegistration(Pharmacy p) {
		return ((Number) ((Map<?, ?>) ((List<?>) get(REG, p.owner()).get("registrations")).get(0)).get("id")).longValue();
	}

	private static String inv(String no, LocalDate day, String available) {
		return "{\"inum\":\"" + no + "\",\"dt\":\"" + day.format(DMY) + "\",\"val\":112.00,\"itcavl\":\"" + available
				+ "\",\"items\":[{\"rt\":12,\"txval\":100.00,\"cgst\":6.00,\"sgst\":6.00,\"igst\":0,\"cess\":0}]}";
	}

	private String payableCredit(Pharmacy p) {
		Map<?, ?> usable = (Map<?, ?>) get(ERP + "/gst/returns", p.owner()).get("itcUsable");
		return new BigDecimal(String.valueOf(usable.get("cgst"))).setScale(2).toPlainString();
	}

	private String itc(Long bill) {
		return jdbc.queryForObject("select itc_status from lylac_erp.erp_purchase_invoice where id = ?", String.class, bill);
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

	private Long receive(Pharmacy p, Long supplier, String no, Long product, LocalDate day) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", unique("B8"));
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 30);
		l.put("quantity", 10);
		l.put("freeQuantity", 0);
		l.put("rate", 10.00);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", day.toString());
		b.put("roundOff", 0);
		b.put("printedTotal", 112.00);
		b.put("lines", List.of(l));
		Long id = ((Number) post(PUR + "/invoices", p.owner(), b).get("id")).longValue();
		post(PUR + "/invoices/" + id + "/receive", p.owner(), null);
		return id;
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
		return (List<Map<String, Object>>) m.get(key);
	}
}
