package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Lylac-One's shared medicine list (docs/v2/medicine-list-plan.md) on PostgreSQL. */
class ErpMedicineListIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String LIST = ERP + "/platform/products";

	private HttpHeaders admin;

	@BeforeEach
	void platformAdmin() {
		admin = login("admin@lylac-one.com", "password");
	}

	@Test
	void aMedicineKeepsItsUnitsPacksAndGst() {
		String name = unique("Dolo 650");
		Map<String, Object> saved = post(LIST, admin, medicine(name, Map.of()));

		assertEquals("TABLET", saved.get("baseUnit"));
		assertEquals(Boolean.TRUE, saved.get("complete"));
		assertEquals(List.of(Map.of("unitCode", "STRIP", "factor", 15, "sellable", true),
				Map.of("unitCode", "BOX", "factor", 150, "sellable", false)), saved.get("packs"), "smallest first");

		Map<String, Object> change = medicine(name, Map.of("gstRate", 12, "status", "RETIRED",
				"packs", List.of(Map.of("unitCode", "STRIP", "factor", 10))));
		Map<String, Object> changed = put(LIST + "/" + saved.get("id"), change);
		assertEquals(12, ((Number) changed.get("gstRate")).intValue());
		assertEquals(List.of(Map.of("unitCode", "STRIP", "factor", 10, "sellable", true)), changed.get("packs"));
		assertEquals("RETIRED", changed.get("status"));
	}

	@Test
	void theSameMedicineIsRefusedAndAWrongOneSaysWhy() {
		String name = unique("Crocin");
		post(LIST, admin, medicine(name, Map.of()));

		assertEquals(409, status(HttpMethod.POST, LIST, admin, medicine("  " + name.toLowerCase() + " ", Map.of())));
		// another maker or strength is another medicine
		post(LIST, admin, medicine(name, Map.of("manufacturer", "Another Maker")));
		post(LIST, admin, medicine(name, Map.of("strength", "1000 mg")));

		String other = unique("Wrong");
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(" ", Map.of())));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("hsnCode", "30045"))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("drugSchedule", "Z"))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("gstRate", 41))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("taxClassId", 999999))));
		assertEquals(400, status(HttpMethod.POST, LIST, admin, medicine(other, Map.of("packs",
				List.of(Map.of("unitCode", "STRIP", "factor", 1))))));
		assertEquals(0, getList(LIST + "?q=" + other, admin).size());
	}

	@Test
	void thePlatformReadsTheListOnePageAtATime() {
		String maker = unique("Maker");
		for (String n : List.of("C", "A", "B")) {
			post(LIST, admin, medicine(n + " " + maker, Map.of("genericName", maker)));
		}

		ResponseEntity<List<Map<String, Object>>> first = rest.exchange(LIST + "?count=2&q=" + maker, HttpMethod.GET,
				new HttpEntity<>(admin), new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals("3", first.getHeaders().getFirst("X-Total-Count"));
		assertEquals(List.of("A " + maker, "B " + maker), first.getBody().stream().map(m -> m.get("name")).toList());
		assertEquals(0, getList(LIST + "?status=RETIRED&q=" + maker, admin).size());
	}

	@Test
	void aLoadAddsTheGoodLinesAndReportsTheOthers() {
		String name = unique("Load");
		List<Map<String, Object>> lines = List.of(medicine(name + " 1", Map.of()),
				medicine(name + " 2", Map.of("taxClassId", 999999)), medicine(name + " 1", Map.of()),
				medicine(name + " 3", Map.of()));

		List<Map<String, Object>> checked = load(lines, true);
		assertEquals(List.of("ADDED", "REFUSED", "SKIPPED", "ADDED"), checked.stream().map(l -> l.get("outcome")).toList());
		assertEquals(0, getList(LIST + "?q=" + name, admin).size(), "a check saves nothing");

		assertEquals(checked, load(lines, false));
		assertEquals(2, getList(LIST + "?q=" + name, admin).size());
		assertEquals(List.of("SKIPPED", "REFUSED", "SKIPPED", "SKIPPED"),
				load(lines, false).stream().map(l -> l.get("outcome")).toList(), "nothing is overwritten");
		assertEquals("SKIPPED", load(List.of(medicine(name.toUpperCase() + "  3", Map.of("manufacturer", "TEST maker"))), false)
				.get(0).get("outcome"), "capitals and spaces do not make another medicine");
		assertEquals("ADDED", load(List.of(medicine(name + " 3", Map.of("manufacturer", "Other maker"))), false)
				.get(0).get("outcome"));
		assertEquals(400, status(HttpMethod.POST, LIST + "/load", admin, Map.of("medicines", List.of())));
	}

	@Test
	void aPharmacyReadsTheActiveListAndSeesWhatItAlreadyHas() {
		Pharmacy p = activatedPharmacy("MEDL");
		Pharmacy other = activatedPharmacy("MEDO");
		String name = unique("Shared");
		Object id = post(LIST, admin, medicine(name, Map.of())).get("id");
		post(LIST, admin, medicine(name + " old", Map.of("status", "RETIRED")));

		assertEquals(404, status(HttpMethod.POST, LIST, p.owner(), medicine(unique("No"), Map.of())));
		assertEquals(404, status(HttpMethod.POST, LIST + "/load", p.owner(), Map.of("medicines", List.of())));

		List<Map<String, Object>> found = getList(ERP + "/catalog/global?q=" + name, p.owner());
		assertEquals(1, found.size(), "a retired medicine is not offered");
		assertNull(found.get(0).get("productId"));

		Long product = newProduct(p, unique("medl"), 0, null, null);
		assertEquals(200, status(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/link", p.owner(),
				Map.of("globalProductId", id)));
		assertEquals(product.intValue(), ((Number) getList(ERP + "/catalog/global?q=" + name, p.owner()).get(0)
				.get("productId")).intValue());
		assertNull(getList(ERP + "/catalog/global?q=" + name, other.owner()).get(0).get("productId"),
				"another pharmacy's product is never shown");
	}

	@Test
	void aPharmacyAddsProductsStraightFromTheList() {
		Pharmacy p = activatedPharmacy("PICK");
		String name = unique("Pick");
		String barcode = String.valueOf(8900000000000L + System.nanoTime() % 1_000_000_000L);
		Object tablet = post(LIST, admin, medicine(name + " tablet", Map.of("gtin", barcode))).get("id");
		Object syrup = post(LIST, admin, medicine(name + " syrup", Map.of("baseUnit", "BOTTLE", "contentQuantity", 100,
				"contentUnit", "ML", "packs", List.of()))).get("id");

		List<Map<String, Object>> added = addFromList(p, pick(tablet, "31.50"), pick(syrup, "80"));

		Map<String, Object> first = added.get(0);
		assertEquals(name + " tablet", first.get("name"));
		assertEquals(tablet, first.get("globalProductId"));
		assertEquals("TABLET", first.get("baseUnit"));
		assertEquals("H", first.get("drugSchedule"));
		assertEquals("30049099", first.get("hsnCode"));
		assertEquals(0, new java.math.BigDecimal("31.50").compareTo(new java.math.BigDecimal(String.valueOf(first.get("price")))),
				"the price of one strip, as typed");
		assertEquals(15, ((Number) first.get("onlineFactor")).intValue());
		List<Map<String, Object>> units = getList(ERP + "/catalog/products/" + first.get("productId") + "/units", p.owner());
		assertEquals(List.of("STRIP 15 " + barcode, "BOX 150 null"),
				units.stream().map(u -> u.get("unitCode") + " " + u.get("factor") + " " + u.get("barcode")).toList());
		assertEquals("BOTTLE", added.get(1).get("baseUnit"));
		assertEquals(2, getList(ERP + "/catalog/global?q=" + name, p.owner()).stream()
				.filter(m -> m.get("productId") != null).count());

		// a correction in the list reaches the pharmacy's product; its price stays its own
		Map<String, Object> change = medicine(name + " tablet", Map.of("gtin", barcode, "drugSchedule", "H1"));
		put(LIST + "/" + tablet, change);
		Map<String, Object> after = get(ERP + "/catalog/products/" + first.get("productId"), p.owner());
		assertEquals("H1", after.get("drugSchedule"));
		assertEquals(first.get("price"), after.get("price"));
	}

	@Test
	void allTheChosenMedicinesAreAddedOrNone() {
		Pharmacy p = activatedPharmacy("PICN");
		String name = unique("None");
		Object good = post(LIST, admin, medicine(name + " good", Map.of())).get("id");
		Map<String, Object> bare = new HashMap<>(Map.of("name", name + " bare"));
		Object incomplete = post(LIST, admin, bare).get("id");
		Object retired = post(LIST, admin, medicine(name + " retired", Map.of("status", "RETIRED"))).get("id");
		String url = ERP + "/catalog/products/from-list";

		assertEquals(409, status(HttpMethod.POST, url, p.owner(), Map.of("medicines",
				List.of(pick(good, "10"), pick(incomplete, "10")))));
		assertEquals(404, status(HttpMethod.POST, url, p.owner(), Map.of("medicines", List.of(pick(good, "10"), pick(retired, "10")))));
		assertEquals(400, status(HttpMethod.POST, url, p.owner(), Map.of("medicines", List.of(pick(good, "0")))));
		assertEquals(400, status(HttpMethod.POST, url, p.owner(), Map.of("medicines", List.of(pick(good, "10"), pick(good, "10")))));
		assertEquals(400, status(HttpMethod.POST, url, p.owner(), Map.of("medicines", List.of())));
		assertEquals(0, getList(ERP + "/catalog/products?q=" + name, p.owner()).size(), "nothing was added");

		addFromList(p, pick(good, "10"));
		ResponseEntity<String> again = exchange(HttpMethod.POST, url, p.owner(), Map.of("medicines", List.of(pick(good, "10"))),
				String.class);
		assertEquals(409, again.getStatusCode().value(), again.getBody());
		assertTrue(again.getBody().contains(name + " good"), "the message names the medicine: " + again.getBody());
	}

	private static Map<String, Object> pick(Object id, String shopPrice) {
		return Map.of("globalProductId", id, "shopPrice", new java.math.BigDecimal(shopPrice));
	}

	@SafeVarargs
	private List<Map<String, Object>> addFromList(Pharmacy p, Map<String, Object>... picks) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(ERP + "/catalog/products/from-list", HttpMethod.POST,
				new HttpEntity<>(Map.of("medicines", List.of(picks)), p.owner()),
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r.getBody();
	}

	private static Map<String, Object> medicine(String name, Map<String, Object> more) {
		Map<String, Object> m = new HashMap<>(Map.of("name", name, "strength", "650 mg", "manufacturer", "Test Maker",
				"hsnCode", "30049099", "drugSchedule", "H", "prescriptionRequired", true, "baseUnit", "TABLET",
				"gstRate", 5));
		m.put("packs", List.of(Map.of("unitCode", "BOX", "factor", 150, "sellable", false),
				Map.of("unitCode", "STRIP", "factor", 15)));
		m.putAll(more);
		return m;
	}

	private List<Map<String, Object>> load(List<Map<String, Object>> lines, boolean check) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(LIST + "/load", HttpMethod.POST,
				new HttpEntity<>(Map.of("medicines", lines, "check", check), admin),
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		assertTrue(r.getBody().size() == lines.size());
		return r.getBody();
	}

	private Map<String, Object> put(String url, Object body) {
		ResponseEntity<Map<String, Object>> r = rest.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, admin),
				new ParameterizedTypeReference<Map<String, Object>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r.getBody();
	}
}
