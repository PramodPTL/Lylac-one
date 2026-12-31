package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * What a purchase bill needs while it is being entered: a product added on the spot, warnings about
 * likely duplicates, product choices that can be told apart, and earlier batches of the chosen product.
 */
class ErpBillEntryIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PRODUCTS = ERP + "/catalog/products";
	private static final String SUGGESTIONS = ERP + "/inventory/batches/suggestions";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	@SuppressWarnings("unchecked")
	void aProductAddedFromABillIsReadyToBuyButNotOnTheOnlineStore() {
		Pharmacy p = ready("NEWP");
		String sku = unique("dolo");
		Map<String, Object> in = product(sku, "Dolo 650 Tablet");
		// the barcode is the strip's own (units plan, phase 2: a list of packs, each with its barcode)
		in.putAll(Map.of("drugSchedule", "h", "prescriptionRequired", true, "baseUnit", "tablet", "packs",
				List.of(Map.of("unitCode", "strip", "factor", 15, "barcode", "8901" + System.nanoTime())), "shopPrice", 100));
		Map<String, Object> made = post(PRODUCTS, p.owner(), in);
		Long id = ((Number) made.get("productId")).longValue();
		assertEquals(sku, made.get("sku"));
		assertEquals("TABLET", made.get("baseUnit"));
		assertEquals("H", made.get("drugSchedule"));
		assertEquals(p.businessId(), made.get("storeId"));

		// worked example "Uneven price": the shop price is for the strip of 15 and kept as typed (units plan,
		// phase 1), where a 2-decimal tablet price times 15 used to make 100.05
		assertEquals(15, made.get("onlineFactor"));
		assertEquals(0, new BigDecimal("100.00").compareTo(new BigDecimal(String.valueOf(made.get("price")))));
		Map<String, Object> loose = post(PRODUCTS, p.owner(), product(unique("syrup"), "Benadryl Syrup"));
		assertEquals(1, loose.get("onlineFactor"));
		assertEquals(0, new BigDecimal("2.27").compareTo(new BigDecimal(String.valueOf(loose.get("price")))));

		List<Map<String, Object>> units = getList(PRODUCTS + "/" + id + "/units", p.owner());
		assertEquals(1, units.size());
		assertEquals("STRIP", units.get(0).get("unitCode"));
		assertEquals(15, units.get(0).get("factor"));
		assertEquals(((List<Map<String, Object>>) in.get("packs")).get(0).get("barcode"), units.get(0).get("barcode"));

		// hidden from shoppers, unlike a product added on the store's product screen
		String shown = unique("shown");
		newProduct(p, shown, 0, null, null);
		assertEquals(Boolean.FALSE, available(id));
		String shop = exchange(HttpMethod.GET, "/api/v2/products?store=" + p.code() + "&count=50", new HttpHeaders(), null,
				String.class).getBody();
		assertTrue(shop.contains(shown), shop);
		assertFalse(shop.contains(sku), "an unpublished product is not listed online");

		// it can be billed at once
		Long supplier = ((Number) post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Any Agency",
				"stateCode", "08", "paymentTermsDays", 30, "openingBalance", 0)).get("id")).longValue();
		Map<String, Object> line = new HashMap<>(Map.of("productId", id, "batchNo", "DL1", "unit", "STRIP", "quantity", 2,
				"freeQuantity", 0, "rate", 20, "mrp", 34, "discountPercent", 0,
				"expiryDate", LocalDate.now().plusYears(1).toString()));
		Map<String, Object> draft = post(ERP + "/purchasing/invoices", p.owner(), Map.of("supplierId", supplier,
				"supplierInvoiceNo", "A-1", "invoiceDate", LocalDate.now().toString(), "roundOff", 0, "lines", List.of(line)));
		post(ERP + "/purchasing/invoices/" + draft.get("id") + "/receive", p.owner(), null);
		Map<String, Object> batch = getList(SUGGESTIONS + "?productId=" + id, p.owner()).get(0);
		assertEquals(30, batch.get("onHand"));
		assertEquals(0, new BigDecimal("34.00").compareTo(new BigDecimal(String.valueOf(batch.get("mrp")))
				.multiply(BigDecimal.valueOf(15)).setScale(2, java.math.RoundingMode.HALF_UP)));
		// MRP per tablet is rounded down, so the whole strip never bills above 34 (units plan, rule 4)
		assertEquals(0, new BigDecimal("2.2666").compareTo(new BigDecimal(String.valueOf(batch.get("mrp")))));
		assertEquals(0, new BigDecimal("1.3333").compareTo(jdbc.queryForObject("select rate from "
				+ "lylac_erp.erp_purchase_invoice_line where product_id = ?", BigDecimal.class, id)), "cost rounds half up");
	}

	@Test
	void aProductIsCheckedBeforeItIsAdded() {
		Pharmacy p = ready("CHKP");
		String sku = unique("chk");
		String barcode = "8902" + System.nanoTime();
		Map<String, Object> first = product(sku, "Azithral 500");
		first.put("barcode", barcode);
		post(PRODUCTS, p.owner(), first);

		assertEquals(409, status(HttpMethod.POST, PRODUCTS, p.owner(), product(sku, "Another")), "SKU taken");
		Map<String, Object> sameBarcode = product(unique("bar"), "Another");
		sameBarcode.put("barcode", barcode);
		assertEquals(409, status(HttpMethod.POST, PRODUCTS, p.owner(), sameBarcode), "barcode taken");
		refused(p, "name", " ");
		refused(p, "sku", "has space");
		refused(p, "shopPrice", 0);
		refused(p, "shopPrice", 1.005);
		refused(p, "barcode", "4".repeat(41));
		refused(p, "hsnCode", "123");
		refused(p, "gstRate", 101);
		refused(p, "drugSchedule", "ZZ");
		refused(p, "packs", List.of(Map.of("unitCode", "STRIP")));
		refused(p, "packs", List.of(Map.of("unitCode", "TABS", "factor", 10)));
		assertEquals(1, jdbc.queryForObject("select count(*) from salesmanager.product where merchant_id = ?", Integer.class,
				p.businessId()), "a refused product leaves nothing behind");
	}

	@Test
	void likelyDuplicatesAreFoundByNameOrBarcodeInThisStoreOnly() {
		Pharmacy a = ready("SIMA");
		Pharmacy b = ready("SIMB");
		String barcode = "8903" + System.nanoTime();
		Map<String, Object> dolo = product(unique("sim"), "Dolo-650 Tablet");
		dolo.putAll(Map.of("baseUnit", "TABLET", "packs", List.of(Map.of("unitCode", "STRIP", "factor", 15, "barcode", barcode))));
		post(PRODUCTS, a.owner(), dolo);
		post(PRODUCTS, a.owner(), product(unique("sim"), "Crocin Advance"));

		assertEquals(List.of("Dolo-650 Tablet"), names(similar(a, "name=DOLO 650 tablet")));
		assertEquals(List.of("Dolo-650 Tablet"), names(similar(a, "name=dolo 650")));
		assertEquals(List.of("Dolo-650 Tablet"), names(similar(a, "name=Something else&barcode=" + barcode)));
		assertEquals(List.of(), names(similar(a, "name=Dolo 500")));
		assertEquals(List.of(), names(similar(a, "")));
		assertEquals(List.of(), names(similar(b, "name=dolo 650&barcode=" + barcode)));

		Map<String, Object> choice = getList(PRODUCTS + "/choices?q=dolo", a.owner()).get(0);
		assertEquals(List.of(Map.of("unitCode", "STRIP", "factor", 15)), choice.get("packs"));
		assertEquals("TABLET", choice.get("baseUnit"));
		assertEquals(List.of(), getList(PRODUCTS + "/choices?q=dolo", b.owner()));
	}

	@Test
	void onlyStaffWhoManageProductsMayAddOne() {
		Pharmacy p = ready("PRMP");
		Employee pharmacist = addEmployee(p.businessId(), p.code());
		Long role = getList(ERP + "/roles", p.owner()).stream().filter(r -> "PHARMACIST".equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", pharmacist.userId(), "branchId", p.businessId(),
				"roleId", role));
		HttpHeaders staff = inBranch(pharmacist.headers(), p.businessId());
		assertEquals(403, status(HttpMethod.POST, PRODUCTS, staff, product(unique("no"), "Not mine")));
		assertEquals(403, status(HttpMethod.GET, PRODUCTS + "/similar?name=x", staff, null));
		assertEquals(200, status(HttpMethod.GET, PRODUCTS + "/choices?q=x", staff, null));
	}

	@Test
	void batchSuggestionsAreOfTheChosenProductInThisBranchOnly() throws Exception {
		Pharmacy p = ready("SUGP");
		Pharmacy other = ready("SUGO");
		Long amox = newProduct(p, unique("amx"), 0, "30041010", 12.0);
		Long cef = newProduct(p, unique("cef"), 0, "30041010", 12.0);
		LocalDate soon = LocalDate.now().plusMonths(6);
		receive(p.owner(), amox, "XB1", soon);
		receive(p.owner(), amox, "B1", soon);
		receive(p.owner(), amox, "B12", soon.plusYears(1));
		receive(p.owner(), cef, "B1C", soon);
		Integer second = addBranch(p, "Second");
		Long elsewhere = newProduct(other, unique("oth"), 0, "30041010", 12.0);
		receive(other.owner(), elsewhere, "B1O", soon);

		// the exact number first, then those starting with it, whatever the case of the text
		assertEquals(List.of("B1", "B12", "XB1"), batchNos(p.owner(), amox, "b1"));
		assertEquals("B12", batchNos(p.owner(), amox, "").get(0), "with no text the latest expiry comes first");
		assertEquals(List.of("B1C"), batchNos(p.owner(), cef, "B1"));
		assertEquals(List.of(), batchNos(p.owner(), amox, "%"));

		Map<String, Object> first = getList(SUGGESTIONS + "?productId=" + amox + "&q=B1", p.owner()).get(0);
		assertEquals(soon.toString(), first.get("expiryDate"));
		assertEquals(10, first.get("onHand"));
		assertEquals(0, new BigDecimal("15").compareTo(new BigDecimal(String.valueOf(first.get("mrp")))));

		assertEquals(List.of(), batchNos(inBranch(p.owner(), second), amox, "B1"), "another branch");
		assertEquals(List.of(), batchNos(other.owner(), amox, "B1"), "another business");
		assertEquals(400, status(HttpMethod.GET, SUGGESTIONS + "?q=B1", p.owner(), null), "a product must be chosen");
	}

	// ----------------------------------------------------------------

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private static Map<String, Object> product(String sku, String name) {
		return new HashMap<>(Map.of("sku", sku, "name", name, "shopPrice", 2.27, "hsnCode", "30049099", "gstRate", 12));
	}

	private void refused(Pharmacy p, String field, Object value) {
		Map<String, Object> in = product(unique("bad"), "Bad one");
		in.put(field, value);
		assertEquals(400, status(HttpMethod.POST, PRODUCTS, p.owner(), in), field + " " + value);
	}

	private void receive(HttpHeaders who, Long product, String batchNo, LocalDate expiry) {
		post(ERP + "/inventory/receipts", who, Map.of("productId", product, "batchNo", batchNo, "expiryDate",
				expiry.toString(), "quantity", 10, "purchaseCost", 10, "sellingPrice", 12, "mrp", 15));
	}

	private List<Map<String, Object>> similar(Pharmacy p, String query) {
		return getList(PRODUCTS + "/similar?" + query, p.owner());
	}

	private static List<Object> names(List<Map<String, Object>> rows) {
		return rows.stream().map(r -> r.get("name")).toList();
	}

	private List<Object> batchNos(HttpHeaders who, Long product, String q) {
		return rest.exchange(SUGGESTIONS + "?productId={p}&q={q}", HttpMethod.GET, new org.springframework.http.HttpEntity<>(who),
				new org.springframework.core.ParameterizedTypeReference<List<Map<String, Object>>>() {
				}, product, q).getBody().stream().map(r -> r.get("batchNo")).toList();
	}

	private Boolean available(Long productId) {
		return jdbc.queryForObject("select available from salesmanager.product where product_id = ?", Boolean.class, productId);
	}
}
