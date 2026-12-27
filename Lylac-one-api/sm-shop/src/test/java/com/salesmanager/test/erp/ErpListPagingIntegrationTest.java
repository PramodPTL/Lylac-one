package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * ERP lists page on PostgreSQL with the total in X-Total-Count, sort only by their whitelisted
 * keys, keep their old answer when no paging is asked for, and stay within one business (ADR 0050).
 */
class ErpListPagingIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SUPPLIERS = ERP + "/purchasing/suppliers";
	private static final String PRODUCTS = ERP + "/catalog/products";

	@Test
	void suppliersPageWithTotalsAndSortOnlyByTheirKeys() {
		Pharmacy p = activatedPharmacy("pg");
		for (String name : List.of("Charak Agencies", "Arogya Distributors", "Bharat Medicos")) {
			post(SUPPLIERS, p.owner(), supplier(name));
		}

		ResponseEntity<List<Map<String, Object>>> first = list(SUPPLIERS + "?count=2&sort=name&direction=asc", p);
		ResponseEntity<List<Map<String, Object>>> second = list(SUPPLIERS + "?page=1&size=2&sort=name&direction=asc", p);
		ResponseEntity<List<Map<String, Object>>> beyond = list(SUPPLIERS + "?page=9&count=2", p);
		assertEquals("3", first.getHeaders().getFirst("X-Total-Count"));
		assertEquals(List.of("Arogya Distributors", "Bharat Medicos"), names(first.getBody()));
		assertEquals(List.of("Charak Agencies"), names(second.getBody()), "size is another name for count");
		assertTrue(beyond.getBody().isEmpty(), "a page past the end is empty");
		assertEquals("3", beyond.getHeaders().getFirst("X-Total-Count"));

		ResponseEntity<List<Map<String, Object>>> desc = list(SUPPLIERS + "?sort=name&direction=desc", p);
		assertEquals(List.of("Charak Agencies", "Bharat Medicos", "Arogya Distributors"), names(desc.getBody()));
		ResponseEntity<List<Map<String, Object>>> found = list(SUPPLIERS + "?q=bharat", p);
		assertEquals(List.of("Bharat Medicos"), names(found.getBody()));
		assertEquals("1", found.getHeaders().getFirst("X-Total-Count"));

		// no paging asked for: every supplier, by name, as before
		assertEquals(List.of("Arogya Distributors", "Bharat Medicos", "Charak Agencies"), names(getList(SUPPLIERS, p.owner())));

		assertEquals(400, status(HttpMethod.GET, SUPPLIERS + "?sort=gstin", p.owner(), null));
		assertEquals(400, status(HttpMethod.GET, SUPPLIERS + "?sort=name&direction=up", p.owner(), null));

		// another business's search finds none of them
		Pharmacy other = activatedPharmacy("pgo");
		ResponseEntity<List<Map<String, Object>>> elsewhere = list(SUPPLIERS + "?q=bharat", other);
		assertTrue(elsewhere.getBody().isEmpty());
		assertEquals("0", elsewhere.getHeaders().getFirst("X-Total-Count"));
	}

	@Test
	void catalogueProductsPageInSqlWithTheirTotal() {
		Pharmacy p = activatedPharmacy("pgp");
		String tag = unique("pp").toLowerCase();
		newProduct(p, tag + "-c", 5, null, null);
		newProduct(p, tag + "-a", 5, null, null);
		newProduct(p, tag + "-b", 5, null, null);

		ResponseEntity<List<Map<String, Object>>> first = list(PRODUCTS + "?q=" + tag + "&count=2&sort=sku", p);
		ResponseEntity<List<Map<String, Object>>> second = list(PRODUCTS + "?q=" + tag + "&page=1&count=2&sort=sku", p);
		assertEquals("3", first.getHeaders().getFirst("X-Total-Count"));
		assertEquals(List.of(tag + "-a", tag + "-b"), skus(first.getBody()));
		assertEquals(List.of(tag + "-c"), skus(second.getBody()));
		ResponseEntity<List<Map<String, Object>>> desc = list(PRODUCTS + "?q=" + tag + "&sort=sku&direction=desc", p);
		assertEquals(List.of(tag + "-c", tag + "-b", tag + "-a"), skus(desc.getBody()));
		assertEquals(400, status(HttpMethod.GET, PRODUCTS + "?sort=price", p.owner(), null));

		ResponseEntity<List<Map<String, Object>>> stock = list(ERP + "/inventory/stock?q=" + tag + "&count=1&sort=sku", p);
		assertEquals("3", stock.getHeaders().getFirst("X-Total-Count"));
		assertEquals(1, stock.getBody().size());

		Pharmacy other = activatedPharmacy("pgq");
		ResponseEntity<List<Map<String, Object>>> elsewhere = list(PRODUCTS + "?q=" + tag, other);
		assertTrue(elsewhere.getBody().isEmpty());
		assertEquals("0", elsewhere.getHeaders().getFirst("X-Total-Count"));
	}

	@Test
	void listsThatAlwaysPagedNowReportTheirTotals() {
		Pharmacy p = activatedPharmacy("pgt");
		for (String path : List.of("/sales/invoices", "/sales/customers", "/sales/returns", "/sales/pos/sessions",
				"/purchasing/invoices", "/purchasing/returns", "/purchasing/expiry-returns", "/inventory/batches",
				"/inventory/movements", "/inventory/reservations", "/inventory/counts", "/payments", "/expenses",
				"/payments/transfers", "/accounting/journals", "/documents", "/audit", "/jobs")) {
			ResponseEntity<List<Map<String, Object>>> r = list(ERP + path + "?page=0&count=5", p);
			assertEquals(HttpStatus.OK, r.getStatusCode(), path);
			assertTrue(r.getHeaders().getFirst("X-Total-Count") != null, path + " reports its total");
		}
		assertEquals(400, status(HttpMethod.GET, ERP + "/sales/invoices?sort=customerAccountId", p.owner(), null));
		assertEquals(400, status(HttpMethod.GET, ERP + "/accounting/journals?sort=narration", p.owner(), null));
		assertEquals(200, status(HttpMethod.GET, ERP + "/sales/invoices?sort=total&direction=desc&q=INV", p.owner(), null));
		assertEquals(200, status(HttpMethod.GET, ERP + "/inventory/batches?sort=expiry&q=B1", p.owner(), null));
		assertEquals(200, status(HttpMethod.GET, ERP + "/payments?sort=amount&method=CASH", p.owner(), null));
	}

	private ResponseEntity<List<Map<String, Object>>> list(String url, Pharmacy p) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(p.owner()),
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), url + " " + r.getBody());
		return r;
	}

	private static List<String> names(List<Map<String, Object>> rows) {
		return rows.stream().map(r -> String.valueOf(r.get("name"))).toList();
	}

	private static List<String> skus(List<Map<String, Object>> rows) {
		return rows.stream().map(r -> String.valueOf(r.get("sku"))).toList();
	}

	private static Map<String, Object> supplier(String name) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("phone", "9829000000");
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return s;
	}
}
