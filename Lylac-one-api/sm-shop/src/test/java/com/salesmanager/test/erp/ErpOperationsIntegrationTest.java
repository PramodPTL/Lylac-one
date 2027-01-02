package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.jobs.application.JobWorker;

/**
 * Phase 9 acceptance criteria (implementation-plan.md, phase 9, v2.0 modules V9.1, V9.4, V9.5) on
 * PostgreSQL: employees are made from the ERP and their sign-in can be turned off, which also ends
 * tokens they hold; issued documents keep the content they were issued with and reprint from it; an
 * import is checked first without changing anything and then brought in whole or not at all; each
 * business sees only its own employees, documents and imports.
 */
class ErpOperationsIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String INV = ERP + "/inventory";
	private static final String SALES = ERP + "/sales";
	private static final String PUR = ERP + "/purchasing";
	private static final String DOCS = ERP + "/documents";
	private static final String IMP = ERP + "/imports";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JobWorker worker;

	// ---------------------------------------------------------------- V9.1 employees

	@Test
	void anOwnerMakesAnEmployeeAndCanTurnTheirSignInOff() {
		Pharmacy p = activatedPharmacy("EMP");
		Pharmacy other = activatedPharmacy("EMPX");
		Integer head = (Integer) get(ERP + "/context", p.owner()).get("branchId");
		Long cashier = roleId(p, "CASHIER");
		String email = unique("staff").toLowerCase() + "@example.com";

		// the first password follows the v1 rule; the e-mail is the sign-in name and must be new
		assertEquals(400, status(HttpMethod.POST, ERP + "/employees", p.owner(), employee(email, "weak", head, cashier)));
		assertEquals(400, status(HttpMethod.POST, ERP + "/employees", p.owner(), employee("not-an-email", "Staff123", head, cashier)));
		assertEquals(409, status(HttpMethod.POST, ERP + "/employees", p.owner(), employee(p.ownerEmail(), "Staff123", head, cashier)));
		// another business's branch is not one this owner can add people to
		Integer otherHead = (Integer) get(ERP + "/context", other.owner()).get("branchId");
		assertEquals(404, status(HttpMethod.POST, ERP + "/employees", p.owner(), employee(email, "Staff123", otherHead, cashier)));

		Map<String, Object> made = post(ERP + "/employees", p.owner(), employee(email, "Staff123", head, cashier));
		Long userId = ((Number) made.get("userId")).longValue();
		assertEquals(email, made.get("userName"));
		assertEquals(Boolean.TRUE, made.get("signInActive"));
		assertEquals(1, ((List<?>) made.get("assignments")).size(), "the role is assigned in the branch");

		// the employee signs in and works with the cashier role; managing people is not part of it
		HttpHeaders staff = login(email, "Staff123");
		assertEquals(200, status(HttpMethod.GET, SALES + "/customers", staff, null));
		assertEquals(403, status(HttpMethod.GET, ERP + "/employees", staff, null));
		assertEquals(403, status(HttpMethod.POST, ERP + "/employees", staff,
				employee(unique("x") + "@example.com", "Staff123", head, cashier)));

		// the owner turns the sign-in off: the token already held stops working and a new sign-in fails
		assertEquals(409, status(HttpMethod.PUT, ERP + "/employees/" + ownerId(p) + "/sign-in/false", p.owner(), null),
				"the owner's own sign-in cannot be turned off");
		assertEquals(404, status(HttpMethod.PUT, ERP + "/employees/" + userId + "/sign-in/false", other.owner(), null),
				"another business cannot reach this employee");
		Map<String, Object> off = exchange(HttpMethod.PUT, ERP + "/employees/" + userId + "/sign-in/false", p.owner(), null,
				Map.class).getBody();
		assertEquals(Boolean.FALSE, off.get("signInActive"));
		int afterOff = status(HttpMethod.GET, SALES + "/customers", staff, null);
		assertTrue(afterOff == 401 || afterOff == 403, "the old token is refused, was " + afterOff);
		ResponseEntity<String> refused = rest.exchange("/api/v1/private/login", HttpMethod.POST,
				new HttpEntity<>(Map.of("username", email, "password", "Staff123")), String.class);
		assertNotEquals(HttpStatus.OK, refused.getStatusCode());

		// and back on
		exchange(HttpMethod.PUT, ERP + "/employees/" + userId + "/sign-in/true", p.owner(), null, Map.class);
		assertEquals(200, status(HttpMethod.GET, SALES + "/customers", login(email, "Staff123"), null));

		assertEquals(3, jdbc.queryForObject("select count(*) from lylac_erp.erp_audit_event where business_id = ? "
				+ "and entity_type = 'Employee' and entity_id = ?", Integer.class, p.businessId(), String.valueOf(userId)),
				"made, turned off and turned on are audited");
		assertTrue(getList(ERP + "/employees", other.owner()).stream().noneMatch(e -> email.equals(e.get("userName"))));
	}

	// ---------------------------------------------------------------- V9.4 documents

	@Test
	void issuedDocumentsKeepWhatTheyShowedAndReprintFromIt() {
		Pharmacy p = ready("DOC");
		Pharmacy other = ready("DOCX");
		Long product = newProduct(p, unique("dc"), 0, "30049099", 12.0);
		Long supplier = id(post(PUR + "/suppliers", p.owner(), Map.of("name", "Marudhar Pharma Distributors",
				"stateCode", "08", "paymentTermsDays", 30, "openingBalance", 0)));
		Long bill = id(post(PUR + "/invoices", p.owner(), bill(supplier, "MP-1001", product, "DOCB1", 20, 50)));
		post(PUR + "/invoices/" + bill + "/receive", p.owner(), null);
		Long customer = id(post(SALES + "/customers", p.owner(), Map.of("name", "Meera Joshi")));
		Long session = id(post(SALES + "/pos/sessions", p.owner(), Map.of("counterName", "Counter 1", "openingFloat", 0)));
		Map<String, Object> line = Map.of("productId", product, "quantity", 2, "discountPercent", 0);
		Object total = post(SALES + "/pos/quote", p.owner(), Map.of("customerId", customer, "lines", List.of(line)))
				.get("grandTotal");
		Map<String, Object> sale = new HashMap<>();
		sale.put("idempotencyKey", unique("bill"));
		sale.put("sessionId", session);
		sale.put("customerId", customer);
		sale.put("lines", List.of(line));
		sale.put("payments", List.of(Map.of("method", "CASH", "amount", total)));
		Map<String, Object> invoice = post(SALES + "/pos/sales", p.owner(), sale);

		// one document per issued invoice and bill, frozen with the names of the day
		List<Map<String, Object>> docs = getList(DOCS, p.owner());
		assertEquals(List.of("SALES_INVOICE", "PURCHASE_BILL"), docs.stream().map(d -> d.get("docType")).toList());
		Map<String, Object> inv = docs.get(0);
		assertEquals(invoice.get("number"), inv.get("number"));
		assertEquals("Meera Joshi", inv.get("partyName"));
		assertEquals("PENDING", inv.get("pdfStatus"));
		Long docId = id(inv);
		assertEquals(1, getList(DOCS + "?q=meera", p.owner()).size(), "search by party");
		assertEquals(1, getList(DOCS + "?type=PURCHASE_BILL&q=" + docs.get(1).get("number"), p.owner()).size());

		// the background job makes the PDF
		worker.runOnce();
		Map<String, Object> view = get(DOCS + "/" + docId, p.owner());
		assertEquals("READY", view.get("pdfStatus"));
		ResponseEntity<byte[]> pdf = exchange(HttpMethod.GET, DOCS + "/" + docId + "/pdf", p.owner(), null, byte[].class);
		assertEquals("%PDF", new String(pdf.getBody(), 0, 4));

		// the customer is renamed; the issued invoice still shows the old name
		Map<String, Object> rename = new HashMap<>();
		rename.put("name", "Meera Vyas");
		rename.put("active", true);
		exchange(HttpMethod.PUT, SALES + "/customers/" + customer, p.owner(), rename, Map.class);
		@SuppressWarnings("unchecked")
		Map<String, Object> content = (Map<String, Object>) get(DOCS + "/" + docId, p.owner()).get("content");
		assertTrue(String.valueOf(content.get("header")).contains("Meera Joshi"));
		assertTrue(!String.valueOf(content.get("header")).contains("Meera Vyas"));

		// a reprint is counted and audited; the database refuses to change or delete issued content
		ResponseEntity<byte[]> copy = exchange(HttpMethod.POST, DOCS + "/" + docId + "/reprint?format=thermal", p.owner(),
				null, byte[].class);
		assertEquals("%PDF", new String(copy.getBody(), 0, 4));
		assertEquals(1, ((Number) get(DOCS + "/" + docId, p.owner()).get("printCount")).intValue());
		assertThrows(Exception.class, () -> jdbc.update("update lylac_erp.erp_document set content = '{}' where id = ?", docId));
		assertThrows(Exception.class, () -> jdbc.update("delete from lylac_erp.erp_document where id = ?", docId));

		// a credit note is issued with the return
		Map<String, Object> ret = new HashMap<>();
		ret.put("invoiceId", invoice.get("id"));
		ret.put("reason", "Wrong strength");
		ret.put("refundMethod", "CASH");
		ret.put("sessionId", session);
		ret.put("lines", List.of(Map.of("invoiceLineId", ((Map<?, ?>) ((List<?>) invoice.get("lines")).get(0)).get("id"),
				"quantity", 1)));
		post(SALES + "/returns", p.owner(), ret);
		assertEquals(1, getList(DOCS + "?type=CREDIT_NOTE", p.owner()).size());

		// attachments: a scan of the paper bill; files are checked by their bytes
		Long billDoc = id(docs.get(1));
		byte[] scan = "%PDF-1.4 scan of the supplier's bill".getBytes();
		Map<String, Object> att = post(DOCS + "/" + billDoc + "/attachments", p.owner(),
				Map.of("fileName", "bill.pdf", "data", Base64.getEncoder().encodeToString(scan)));
		assertEquals("application/pdf", att.get("contentType"));
		assertEquals(400, status(HttpMethod.POST, DOCS + "/" + billDoc + "/attachments", p.owner(),
				Map.of("fileName", "bill.pdf", "data", Base64.getEncoder().encodeToString("MZ not a pdf".getBytes()))));
		ResponseEntity<byte[]> back = exchange(HttpMethod.GET, DOCS + "/" + billDoc + "/attachments/" + id(att), p.owner(),
				null, byte[].class);
		assertEquals(new String(scan), new String(back.getBody()));

		// another business sees none of it
		assertEquals(404, status(HttpMethod.GET, DOCS + "/" + docId, other.owner(), null));
		assertEquals(404, status(HttpMethod.GET, DOCS + "/" + docId + "/pdf", other.owner(), null));
		assertEquals(404, status(HttpMethod.GET, DOCS + "/" + billDoc + "/attachments/" + id(att), other.owner(), null));
		assertEquals(404, status(HttpMethod.POST, DOCS + "/" + billDoc + "/attachments", other.owner(),
				Map.of("fileName", "x.pdf", "data", Base64.getEncoder().encodeToString(scan))));
		assertEquals(0, getList(DOCS, other.owner()).size());
	}

	// ---------------------------------------------------------------- V9.5 data import

	@Test
	void aProductFileIsCheckedFirstAndBroughtInOnce() {
		Pharmacy p = ready("IMP");
		String a = unique("IA"), b = unique("IB");
		String bad = "sku,name,price,hsn_code,gst_rate,prescription_required,drug_schedule\n"
				+ a + ",Paracetamol 500 mg,25.50,30049099,12,no,\n"
				+ a + ",Duplicate row,10,3004,12,no,\n"
				+ b + ",,abc,12,200,maybe,Q\n";
		Map<String, Object> checked = post(IMP, p.owner(), Map.of("kind", "PRODUCTS", "fileName", "products.csv", "content", bad));
		assertEquals("INVALID", checked.get("status"));
		assertEquals(3, ((Number) checked.get("rowCount")).intValue());
		List<Map<String, Object>> errors = list(checked, "errors");
		assertTrue(errors.stream().anyMatch(e -> ((Number) e.get("row")).intValue() == 3 && "sku".equals(e.get("column"))));
		for (String col : List.of("name", "price", "hsn_code", "gst_rate", "prescription_required", "drug_schedule")) {
			assertTrue(errors.stream().anyMatch(e -> ((Number) e.get("row")).intValue() == 4 && col.equals(e.get("column"))),
					"row 4 reports " + col + ": " + errors);
		}
		Long badId = id(checked);
		assertEquals(0, products(p, a), "a dry run makes nothing");
		assertEquals(409, status(HttpMethod.POST, IMP + "/" + badId + "/commit", p.owner(), null));
		String report = exchange(HttpMethod.GET, IMP + "/" + badId + "/errors.csv", p.owner(), null, String.class).getBody();
		assertTrue(report.startsWith("row,column,problem"));
		assertTrue(report.contains("4,price,"));

		String good = "SKU,Name,Price,HSN Code,GST Rate,Prescription Required,Drug Schedule\n"
				+ a + ",Paracetamol 500 mg,25.50,30049099,12,no,OTC\n"
				+ b + ",\"Amoxicillin 250 mg, capsules\",80,30041010,12,yes,H\n";
		Map<String, Object> ok = post(IMP, p.owner(), Map.of("kind", "PRODUCTS", "fileName", "products.csv", "content", good));
		assertEquals("VALID", ok.get("status"), String.valueOf(ok.get("errors")));
		Map<String, Object> done = post(IMP + "/" + id(ok) + "/commit", p.owner(), null);
		assertEquals("COMMITTED", done.get("status"));
		assertEquals(1, products(p, a));
		assertEquals(1, products(p, b));
		assertEquals("30041010", jdbc.queryForObject("select d.hsn_code from lylac_storefront.pharmacy_product d "
				+ "join salesmanager.product x on x.product_id = d.product_id where x.sku = ? and x.merchant_id = ?",
				String.class, b, storeId(p)));
		assertEquals(409, status(HttpMethod.POST, IMP + "/" + id(ok) + "/commit", p.owner(), null), "a file goes in once");

		// opening stock for the new products: valued at cost against opening balances
		String stock = "sku,batch_no,expiry_date,mfg_date,quantity,purchase_cost,mrp,selling_price\n"
				+ a + ",PA01," + LocalDate.now().plusYears(2) + ",01/2026,100,18.40,25.50,25.50\n"
				+ b + ",AM01,06/" + (LocalDate.now().getYear() + 2) + ",,40,52.00,80,76\n";
		Map<String, Object> st = post(IMP, p.owner(), Map.of("kind", "OPENING_STOCK", "content", stock));
		assertEquals("VALID", st.get("status"), String.valueOf(st.get("errors")));
		post(IMP + "/" + id(st) + "/commit", p.owner(), null);
		assertMoney("3920.00", roleBalance(p, "STOCK"));
		assertMoney("-3920.00", roleBalance(p, "OPENING_BALANCE"));
		assertEquals(140, jdbc.queryForObject("select sum(b.on_hand) from lylac_erp.erp_inventory_balance b where b.business_id = ?",
				Integer.class, p.businessId()));
		// the same batch again is refused at the check, so it cannot be counted twice
		Map<String, Object> again = post(IMP, p.owner(), Map.of("kind", "OPENING_STOCK", "content", stock));
		assertEquals("INVALID", again.get("status"));
		assertTrialBalanceBalances(p);
	}

	// ---- units plan, phase 5 ----

	@Test
	void anImportedProductHasTheUnitsOfTheSameProductAddedInTheForm() {
		Pharmacy p = ready("IMU");
		// the sample files: a tablet by the strip, a syrup with its content, a tin; they go in as they are
		String sample = exchange(HttpMethod.GET, IMP + "/samples/PRODUCTS", p.owner(), null, String.class).getBody();
		assertTrue(sample.startsWith("sku,name,price,hsn_code,gst_rate,prescription_required,drug_schedule,composition,"
				+ "base_unit,pack_unit,pack_size,loose_sale,content_quantity,content_unit,barcode"), sample);
		assertEquals(4, sample.split("\r\n").length, sample);
		// a screen matches the columns of any other file to these
		Map<String, Object> columns = get(IMP + "/templates/PRODUCTS/columns", p.owner());
		assertEquals(List.of(sample.split("\r\n")[0].split(",")), columns.get("columns"));
		assertEquals(List.of("sku", "name", "price"), columns.get("required"));
		Map<String, Object> products = post(IMP, p.owner(), Map.of("kind", "PRODUCTS", "content", sample));
		assertEquals("VALID", products.get("status"), String.valueOf(products.get("errors")));
		post(IMP + "/" + id(products) + "/commit", p.owner(), null);
		Long tablet = productId(p, "DOLO650-15");
		Long syrup = productId(p, "BENADRYL-100");
		Long tin = productId(p, "CERELAC-300");

		// the same tablet through the add-product form
		Map<String, Object> form = new HashMap<>();
		form.put("sku", unique("FORM"));
		form.put("name", "Dolo 650 Tablet");
		form.put("shopPrice", 30.91);
		form.put("hsnCode", "30049099");
		form.put("gstRate", 12);
		form.put("baseUnit", "TABLET");
		form.put("looseSaleAllowed", true);
		form.put("packs", List.of(Map.of("unitCode", "STRIP", "factor", 15)));
		Long formed = ((Number) post(ERP + "/catalog/products", p.owner(), form).get("productId")).longValue();
		Map<String, Object> imported = get(ERP + "/catalog/products/" + tablet, p.owner());
		Map<String, Object> typed = get(ERP + "/catalog/products/" + formed, p.owner());
		for (String field : List.of("baseUnit", "onlineUnit", "onlineFactor", "looseSaleAllowed", "price", "hsnCode")) {
			assertEquals(String.valueOf(typed.get(field)), String.valueOf(imported.get(field)), field);
		}
		assertEquals("STRIP", imported.get("onlineUnit"));
		assertEquals(List.of(List.of("STRIP", 15)), units(p, tablet));
		assertEquals(units(p, formed), units(p, tablet));
		Map<String, Object> bottle = get(ERP + "/catalog/products/" + syrup, p.owner());
		assertEquals(List.of("BOTTLE", "BOTTLE", "ML"), List.of(bottle.get("baseUnit"), bottle.get("onlineUnit"),
				bottle.get("contentUnit")));
		assertMoney("100.000", bottle.get("contentQuantity"));
		assertEquals("TIN", get(ERP + "/catalog/products/" + tin, p.owner()).get("baseUnit"));

		// the shop says what the price is for
		Map<String, Object> shop = rest.getForObject("/api/v1/product/" + tablet + "?store=" + p.code(), Map.class);
		assertEquals(Map.of("unit", "STRIP", "factor", 15, "baseUnit", "TABLET"), Map.of("unit",
				soldAs(shop).get("unit"), "factor", soldAs(shop).get("factor"), "baseUnit", soldAs(shop).get("baseUnit")));
		Map<String, Object> shopSyrup = rest.getForObject("/api/v1/product/" + syrup + "?store=" + p.code(), Map.class);
		assertEquals("ML", soldAs(shopSyrup).get("contentUnit"));

		// a row that breaks a form rule is reported, and nothing is made
		String bad = "sku,name,price,base_unit,pack_unit,pack_size,content_quantity,content_unit\n"
				+ unique("B1") + ",Wrong pack,10,TABLET,STRIPX,10,,\n"
				+ unique("B2") + ",Content without unit,10,BOTTLE,,,100,\n"
				+ unique("B3") + ",Pack without size,10,TABLET,STRIP,,,\n";
		List<Map<String, Object>> errors = list(post(IMP, p.owner(), Map.of("kind", "PRODUCTS", "content", bad)), "errors");
		assertEquals(List.of(2, 3, 4), errors.stream().map(e -> ((Number) e.get("row")).intValue()).distinct().toList(),
				errors.toString());

		// opening stock: the sample's strips, bottles and tins, priced for one of that unit
		String stock = exchange(HttpMethod.GET, IMP + "/samples/OPENING_STOCK", p.owner(), null, String.class).getBody();
		Map<String, Object> st = post(IMP, p.owner(), Map.of("kind", "OPENING_STOCK", "content", stock));
		assertEquals("VALID", st.get("status"), String.valueOf(st.get("errors")));
		post(IMP + "/" + id(st) + "/commit", p.owner(), null);
		Map<String, Object> strips = jdbc.queryForMap("select b.on_hand, t.purchase_cost, t.mrp from "
				+ "lylac_erp.erp_inventory_balance b join lylac_erp.erp_inventory_batch t on t.id = b.batch_id "
				+ "where b.business_id = ? and b.product_id = ?", p.businessId(), tablet);
		assertEquals(150, ((Number) strips.get("on_hand")).intValue(), "10 strips of 15");
		assertMoney("1.4333", strips.get("purchase_cost"));
		assertMoney("2.0606", strips.get("mrp"));
		assertEquals(24, jdbc.queryForObject("select sum(on_hand) from lylac_erp.erp_inventory_balance where business_id = ? "
				+ "and product_id = ?", Integer.class, p.businessId(), syrup));

		// a blank unit is read as tablets only for a product with no packs, so strips are never read as tablets
		String blank = "sku,batch_no,expiry_date,quantity,unit,purchase_cost\n"
				+ "DOLO650-15,X1," + LocalDate.now().plusYears(1) + ",10,,21.50\n"
				+ "DOLO650-15,X2," + LocalDate.now().plusYears(1) + ",10,BOX,21.50\n"
				+ "BENADRYL-100,X3," + LocalDate.now().plusYears(1) + ",5,,98\n";
		List<Map<String, Object>> stockErrors = list(post(IMP, p.owner(), Map.of("kind", "OPENING_STOCK", "content", blank)),
				"errors");
		assertEquals(List.of("2:unit", "3:unit"), stockErrors.stream().map(e -> e.get("row") + ":" + e.get("column")).toList(),
				stockErrors.toString());
		assertTrialBalanceBalances(p);
	}

	private Long productId(Pharmacy p, String sku) {
		return jdbc.queryForObject("select product_id from salesmanager.product where sku = ? and merchant_id = ?", Long.class,
				sku, storeId(p));
	}

	private List<List<Object>> units(Pharmacy p, Long product) {
		return getList(ERP + "/catalog/products/" + product + "/units", p.owner()).stream()
				.filter(u -> ((Number) u.get("factor")).intValue() > 1)
				.map(u -> List.<Object>of(u.get("unitCode"), ((Number) u.get("factor")).intValue())).toList();
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> soldAs(Map<String, Object> product) {
		return (Map<String, Object>) product.get("soldAs");
	}

	@Test
	void partiesAndBalancesComeInWholeOrNotAtAll() {
		Pharmacy p = ready("IMQ");
		Pharmacy other = ready("IMQX");
		String customers = "name,phone,gstin,state_code,credit_allowed,credit_limit,credit_days,opening_balance\n"
				+ "Walk-in regular,,,,no,,,\n"
				+ "Shree Clinic,9876500001," + gstin("08", "AAACS1234K") + ",08,yes,20000,30,1500.00\n";
		Map<String, Object> c = post(IMP, p.owner(), Map.of("kind", "CUSTOMERS", "content", customers));
		assertEquals("VALID", c.get("status"), String.valueOf(c.get("errors")));

		// a failure while importing leaves nothing behind: with the opening balances account switched
		// off, the second row's opening balance cannot post, so the first row's customer is not kept either
		String opening = code(p, "OPENING_BALANCE");
		jdbc.update("update lylac_erp.erp_account set active = false where business_id = ? and code = ?", p.businessId(), opening);
		assertEquals(400, status(HttpMethod.POST, IMP + "/" + id(c) + "/commit", p.owner(), null));
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_customer_account where business_id = ? "
				+ "and name in ('Shree Clinic', 'Walk-in regular')", Integer.class, p.businessId()));
		assertEquals("VALID", get(IMP + "/" + id(c), p.owner()).get("status"));
		jdbc.update("update lylac_erp.erp_account set active = true where business_id = ? and code = ?", p.businessId(), opening);
		post(IMP + "/" + id(c) + "/commit", p.owner(), null);
		Long clinic = jdbc.queryForObject("select id from lylac_erp.erp_customer_account where business_id = ? "
				+ "and name = 'Shree Clinic'", Long.class, p.businessId());
		assertMoney("1500.00", partyBalance(p, "RECEIVABLE", "CUSTOMER", clinic));

		String suppliers = "name,gstin,payment_terms_days,opening_balance,drug_licence\n"
				+ "Marwar Medical Agencies," + gstin("08", "AAACM1234K") + ",45,8200.50,RJ-JOD-2024-0042\n"
				+ "Second with the same GSTIN," + gstin("08", "AAACM1234K") + ",0,0,\n";
		Map<String, Object> s = post(IMP, p.owner(), Map.of("kind", "SUPPLIERS", "content", suppliers));
		assertEquals("INVALID", s.get("status"));
		assertEquals(1, ((Number) s.get("errorCount")).intValue());
		s = post(IMP, p.owner(), Map.of("kind", "SUPPLIERS", "content", suppliers.substring(0, suppliers.lastIndexOf("Second"))));
		post(IMP + "/" + id(s) + "/commit", p.owner(), null);
		assertMoney("-8200.50", roleBalance(p, "PAYABLE"));

		// ledger balances: document-kept and cash accounts are refused; the difference goes to opening balances
		String refused = "account_code,debit,credit,narration\n" + code(p, "RECEIVABLE") + ",100,,x\n"
				+ cashCode(p) + ",100,,x\n9999,1,,x\n";
		Map<String, Object> r = post(IMP, p.owner(), Map.of("kind", "OPENING_BALANCES", "content", refused));
		assertEquals(3, ((Number) r.get("errorCount")).intValue(), String.valueOf(r.get("errors")));
		String balances = "account_code,debit,credit,narration\n" + code(p, "CAPITAL") + ",,12000,Owner's capital\n";
		Map<String, Object> ob = post(IMP, p.owner(), Map.of("kind", "OPENING_BALANCES", "content", balances));
		assertEquals("VALID", ob.get("status"), String.valueOf(ob.get("errors")));
		post(IMP + "/" + id(ob) + "/commit", p.owner(), null);
		assertMoney("-12000.00", roleBalance(p, "CAPITAL"));
		// opening balances: customer 1,500 credit; supplier 8,200.50 debit; capital 12,000 debit
		assertMoney("18700.50", roleBalance(p, "OPENING_BALANCE"));
		assertTrialBalanceBalances(p);

		// imports belong to the business and need the import permission
		assertEquals(404, status(HttpMethod.GET, IMP + "/" + id(ob), other.owner(), null));
		assertEquals(404, status(HttpMethod.POST, IMP + "/" + id(ob) + "/commit", other.owner(), null));
		assertEquals(0, getList(IMP, other.owner()).size());
		Employee clerk = addEmployee(storeId(p), p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", clerk.userId(),
				"branchId", storeId(p), "roleId", roleId(p, "CASHIER")));
		assertEquals(403, status(HttpMethod.POST, IMP, clerk.headers(), Map.of("kind", "CUSTOMERS", "content", customers)));
	}

	// ---------------------------------------------------------------- helpers

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(INV + "/activation", p.owner(), null);
		return p;
	}

	private Integer storeId(Pharmacy p) {
		return (Integer) get(ERP + "/context", p.owner()).get("branchId");
	}

	private Long ownerId(Pharmacy p) {
		return getList(ERP + "/employees", p.owner()).stream().filter(e -> Boolean.TRUE.equals(e.get("owner")))
				.map(e -> ((Number) e.get("userId")).longValue()).findFirst().orElseThrow();
	}

	private Long roleId(Pharmacy p, String code) {
		return getList(ERP + "/roles", p.owner()).stream().filter(r -> code.equals(r.get("code"))).map(r -> id(r))
				.findFirst().orElseThrow();
	}

	private static Map<String, Object> employee(String email, String password, Integer branchId, Long roleId) {
		Map<String, Object> m = new HashMap<>();
		m.put("email", email);
		m.put("firstName", "Sunita");
		m.put("lastName", "Rathore");
		m.put("password", password);
		m.put("branchId", branchId);
		m.put("roleId", roleId);
		return m;
	}

	private int products(Pharmacy p, String sku) {
		return jdbc.queryForObject("select count(*) from salesmanager.product where sku = ? and merchant_id = ?",
				Integer.class, sku, storeId(p));
	}

	private String code(Pharmacy p, String role) {
		return jdbc.queryForObject("select a.code from lylac_erp.erp_account a join lylac_erp.erp_posting_rule r "
				+ "on r.account_id = a.id where r.business_id = ? and r.role = ?", String.class, p.businessId(), role);
	}

	private String cashCode(Pharmacy p) {
		getList(ERP + "/payments/accounts", p.owner());
		return jdbc.queryForObject("select a.code from lylac_erp.erp_account a join lylac_erp.erp_cash_bank_account c "
				+ "on c.account_id = a.id where c.business_id = ? order by c.id limit 1", String.class, p.businessId());
	}

	private static Map<String, Object> bill(Long supplier, String no, Long product, String batch, int qty, double rate) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", batch);
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 120);
		l.put("sellingPrice", 112);
		l.put("quantity", qty);
		l.put("freeQuantity", 0);
		l.put("rate", rate);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0);
		b.put("lines", List.of(l));
		return b;
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
		return (List<Map<String, Object>>) m.get(key);
	}

	private static long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}

	private BigDecimal roleBalance(Pharmacy p, String role) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ?", BigDecimal.class, p.businessId(), role);
	}

	private BigDecimal partyBalance(Pharmacy p, String role, String partyType, Long partyId) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ? and l.party_type = ? and l.party_id = ?", BigDecimal.class,
				p.businessId(), role, partyType, partyId);
	}

	private void assertTrialBalanceBalances(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit"))).compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))));
	}
}
