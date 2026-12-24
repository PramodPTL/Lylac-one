package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Customer frontend Phase 4, 4.2 (and N3) on PostgreSQL: a signed-in customer downloads the GST
 * invoice of their own dispatched order, and the credit note once that order is cancelled, through
 * {@code GET /api/v1/auth/orders/{id}/invoice} and {@code /credit-note}. Every other case answers the
 * same 404: another customer, another store's code for the same order id, an order of another
 * business, a store not on the ERP, a document not issued yet, a guest order and ids guessed from
 * the invoice or document tables. A customer token never opens the staff invoice route.
 */
class ErpCustomerInvoiceIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void theOwnerDownloadsTheInvoiceOnceIssuedAndTheCreditNoteAfterACancel() throws Exception {
		Pharmacy p = ready("CINV");
		Long product = stockedProduct(p);
		String email = register(p);
		HttpHeaders buyer = bearer(p, email);
		long orderId = checkout(p, product, buyer);

		// placed, not yet dispatched: an ERP store offers the invoice later
		JsonNode detail = detail(p.code(), orderId, buyer);
		assertFalse(detail.get("invoice").get("available").asBoolean());
		assertTrue(detail.get("creditNote") == null || detail.get("creditNote").isNull());
		assertEquals(404, download(p.code(), orderId, "invoice", buyer).getStatusCode().value());
		assertEquals(404, download(p.code(), orderId, "credit-note", buyer).getStatusCode().value());

		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));

		String number = jdbc.queryForObject(
				"select number from lylac_erp.erp_sales_invoice where business_id = ? and order_id = ?", String.class,
				p.businessId(), orderId);
		detail = detail(p.code(), orderId, buyer);
		assertTrue(detail.get("invoice").get("available").asBoolean());
		assertEquals(number, detail.get("invoice").get("number").asText());
		assertEquals(LocalDate.now().toString(), detail.get("invoice").get("date").asText());

		ResponseEntity<byte[]> pdf = download(p.code(), orderId, "invoice", buyer);
		assertEquals(HttpStatus.OK, pdf.getStatusCode());
		assertEquals(MediaType.APPLICATION_PDF, pdf.getHeaders().getContentType());
		assertTrue(new String(pdf.getBody(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
		String disposition = pdf.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
		assertTrue(disposition.startsWith("attachment"), disposition);
		assertTrue(disposition.contains("invoice-" + number.replaceAll("[^A-Za-z0-9_-]+", "-") + ".pdf"), disposition);
		assertFalse(disposition.contains("/"), disposition);
		assertTrue(pdf.getHeaders().getCacheControl().contains("no-store"));
		assertEquals("nosniff", pdf.getHeaders().getFirst("X-Content-Type-Options"));
		// the document as issued: the stored original, not a reprint
		byte[] stored = jdbc.queryForObject("select pdf from lylac_erp.erp_document where business_id = ? "
				+ "and doc_type = 'SALES_INVOICE' and number = ?", byte[].class, p.businessId(), number);
		assertTrue(java.util.Arrays.equals(stored, pdf.getBody()), "the issued PDF");

		// cancelled after dispatch: a credit note is raised and both documents are offered (N3)
		assertEquals(200, setOrderStatus(p, orderId, "CANCELED"));
		detail = detail(p.code(), orderId, buyer);
		assertTrue(detail.get("invoice").get("available").asBoolean());
		assertTrue(detail.get("creditNote").get("available").asBoolean());
		String noteNumber = detail.get("creditNote").get("number").asText();
		ResponseEntity<byte[]> note = download(p.code(), orderId, "credit-note", buyer);
		assertEquals(HttpStatus.OK, note.getStatusCode());
		assertTrue(new String(note.getBody(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
		assertTrue(note.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)
				.contains("credit-note-" + noteNumber.replaceAll("[^A-Za-z0-9_-]+", "-") + ".pdf"));
		assertEquals(HttpStatus.OK, download(p.code(), orderId, "invoice", buyer).getStatusCode());
	}

	@Test
	void nobodyElseGetsTheDocumentsOfAnOrder() throws Exception {
		Pharmacy p = ready("CINA");
		Pharmacy other = ready("CINB");
		Long product = stockedProduct(p);
		Long otherProduct = stockedProduct(other);
		String email = register(p);
		HttpHeaders buyer = bearer(p, email);
		HttpHeaders stranger = bearer(p, register(p));
		long orderId = checkout(p, product, buyer);
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		assertEquals(HttpStatus.OK, download(p.code(), orderId, "invoice", buyer).getStatusCode());

		// another customer of the same store
		assertEquals(404, detailStatus(p.code(), orderId, stranger));
		assertEquals(404, download(p.code(), orderId, "invoice", stranger).getStatusCode().value());
		assertEquals(404, download(p.code(), orderId, "credit-note", stranger).getStatusCode().value());
		// no token
		assertEquals(401, download(p.code(), orderId, "invoice", new HttpHeaders()).getStatusCode().value());
		// the right customer, another store's code for the same order id
		assertEquals(404, download(other.code(), orderId, "invoice", buyer).getStatusCode().value());
		assertEquals(404, detailStatus(other.code(), orderId, buyer));

		// an order of another business, dispatched and invoiced there, asked for at this store
		HttpHeaders otherBuyer = bearer(other, register(other));
		long otherOrder = checkout(other, otherProduct, otherBuyer);
		assertEquals(200, setOrderStatus(other, otherOrder, "PROCESSED"));
		assertEquals(200, setOrderStatus(other, otherOrder, "OUT_FOR_DELIVERY"));
		assertEquals(404, download(p.code(), otherOrder, "invoice", otherBuyer).getStatusCode().value());
		assertEquals(404, download(p.code(), otherOrder, "invoice", buyer).getStatusCode().value());
		assertEquals(HttpStatus.OK, download(other.code(), otherOrder, "invoice", otherBuyer).getStatusCode());

		// a guest order of the same store is nobody's to download
		long guestOrder = guestCheckout(p, product);
		assertEquals(200, setOrderStatus(p, guestOrder, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, guestOrder, "OUT_FOR_DELIVERY"));
		assertEquals(404, download(p.code(), guestOrder, "invoice", buyer).getStatusCode().value());

		// ids guessed from the invoice and document tables lead nowhere (unless one is the caller's own order id)
		Long invoiceId = jdbc.queryForObject("select id from lylac_erp.erp_sales_invoice where business_id = ? and order_id = ?",
				Long.class, p.businessId(), orderId);
		Long documentId = jdbc.queryForObject("select id from lylac_erp.erp_document where business_id = ? "
				+ "and doc_type = 'SALES_INVOICE' and source_id = ?", Long.class, p.businessId(), invoiceId);
		for (Long guess : new Long[] { invoiceId, documentId }) {
			if (guess != orderId) {
				assertEquals(404, download(p.code(), guess, "invoice", buyer).getStatusCode().value(), "guessed id " + guess);
			}
		}
		assertNotEquals(0, invoiceId);

		// a customer token never opens the staff invoice route
		ResponseEntity<String> staff = rest.exchange(ERP + "/sales/invoices/" + invoiceId + "/pdf", HttpMethod.GET,
				new HttpEntity<>(buyer), String.class);
		assertTrue(staff.getStatusCode().value() == 401 || staff.getStatusCode().value() == 403,
				"staff route answered " + staff.getStatusCode());
	}

	@Test
	void aStoreNotOnTheErpOffersNoInvoice() throws Exception {
		Pharmacy p = signupPharmacy("CINN");
		configureCod(p);
		Long product = newProduct(p, unique("ni"), 10, null, null);
		String email = register(p);
		HttpHeaders buyer = bearer(p, email);
		long orderId = checkout(p, product, buyer);
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));

		JsonNode detail = detail(p.code(), orderId, buyer);
		assertTrue(detail.get("invoice") == null || detail.get("invoice").isNull(), "no invoice field: " + detail.get("invoice"));
		assertEquals(404, download(p.code(), orderId, "invoice", buyer).getStatusCode().value());
		assertNull(jdbc.queryForObject("select max(id) from lylac_erp.erp_sales_invoice where order_id = ?", Long.class,
				orderId));
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		return p;
	}

	private Long stockedProduct(Pharmacy p) {
		Long product = newProduct(p, unique("inv"), 0, "30049099", 12.0);
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", unique("B"));
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 20);
		body.put("purchaseCost", 15);
		body.put("sellingPrice", 25);
		body.put("mrp", 30);
		post(ERP + "/inventory/receipts", p.owner(), body);
		return product;
	}

	private void configureCod(Pharmacy p) {
		String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/modules/payment?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, p.owner()), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private String register(Pharmacy p) {
		String email = unique("cust").toLowerCase() + "@orders.test";
		Map<String, Object> customer = new HashMap<>();
		customer.put("emailAddress", email);
		customer.put("userName", email);
		customer.put("password", PASSWORD);
		customer.put("gender", "M");
		customer.put("language", "en");
		customer.put("storeCode", p.code());
		customer.put("billing", Map.of("firstName", "Neha", "lastName", "Jain", "country", "IN", "address", "5 Sardarpura",
				"city", "Jodhpur", "postalCode", "342003", "stateProvince", "RJ", "phone", "9000000002"));
		ResponseEntity<String> r = rest.postForEntity("/api/v1/customer/register?store=" + p.code(), customer, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return email;
	}

	private HttpHeaders bearer(Pharmacy p, String email) throws Exception {
		ResponseEntity<String> login = rest.postForEntity("/api/v1/customer/login?store=" + p.code(),
				Map.of("username", email, "password", PASSWORD), String.class);
		assertEquals(HttpStatus.OK, login.getStatusCode(), login.getBody());
		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(JSON.readTree(login.getBody()).get("token").asText());
		return headers;
	}

	private String cart(Pharmacy p, Long product) throws Exception {
		String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class, product);
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":1}", json(new HttpHeaders())), String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		return JSON.readTree(cart.getBody()).get("code").asText();
	}

	private String payment(Pharmacy p, String code) throws Exception {
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + code + "?store=" + p.code(), String.class).getBody());
		return "\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
				+ "\"amount\":\"" + total.get("total").asText() + "\"}";
	}

	/** A signed-in checkout of one unit; the order id. */
	private long checkout(Pharmacy p, Long product, HttpHeaders buyer) throws Exception {
		String code = cart(p, product);
		ResponseEntity<String> r = rest.exchange("/api/v1/auth/cart/" + code + "/checkout?store=" + p.code(),
				HttpMethod.POST, new HttpEntity<>("{\"currency\":\"INR\"," + payment(p, code) + "}", json(buyer)),
				String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private long guestCheckout(Pharmacy p, Long product) throws Exception {
		String code = cart(p, product);
		String order = "{\"customer\":{\"emailAddress\":\"" + unique("guest") + "@orders.test\",\"firstName\":\"Ravi\","
				+ "\"lastName\":\"Mehta\",\"billing\":{\"firstName\":\"Ravi\",\"lastName\":\"Mehta\",\"address\":\"9 Paota\","
				+ "\"city\":\"Jodhpur\",\"postalCode\":\"342006\",\"country\":\"IN\",\"stateProvince\":\"RJ\","
				+ "\"phone\":\"9000000003\"}},\"currency\":\"INR\"," + payment(p, code) + "}";
		ResponseEntity<String> r = rest.exchange("/api/v1/cart/" + code + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(order, json(new HttpHeaders())), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private int setOrderStatus(Pharmacy p, long orderId, String status) {
		ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
				HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", p.owner()), String.class);
		return r.getStatusCode().value();
	}

	private JsonNode detail(String store, long orderId, HttpHeaders who) throws Exception {
		ResponseEntity<String> r = rest.exchange("/api/v1/auth/orders/" + orderId + "?store=" + store, HttpMethod.GET,
				new HttpEntity<>(who), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody());
	}

	private int detailStatus(String store, long orderId, HttpHeaders who) {
		return rest.exchange("/api/v1/auth/orders/" + orderId + "?store=" + store, HttpMethod.GET, new HttpEntity<>(who),
				String.class).getStatusCode().value();
	}

	private ResponseEntity<byte[]> download(String store, long orderId, String document, HttpHeaders who) {
		return rest.exchange("/api/v1/auth/orders/" + orderId + "/" + document + "?store=" + store, HttpMethod.GET,
				new HttpEntity<>(who), byte[].class);
	}

	private static HttpHeaders json(HttpHeaders headers) {
		HttpHeaders all = new HttpHeaders();
		all.addAll(headers);
		all.setContentType(MediaType.APPLICATION_JSON);
		return all;
	}
}
