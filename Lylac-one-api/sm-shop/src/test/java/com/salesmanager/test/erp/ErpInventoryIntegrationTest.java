package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.inventory.application.InventoryHousekeeping;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.application.InventoryService.BatchSpec;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.domain.StockReservation;
import com.lylac.erp.inventory.infrastructure.StockReservationRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Phase 2 acceptance criteria (implementation-plan.md, phase 2: product master and batch inventory)
 * on PostgreSQL: FEFO, reservations that cannot oversell, the movement ledger, opening stock from
 * v1, the online order flow, stock counts and isolation between businesses.
 */
class ErpInventoryIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private InventoryService inventory;
	@Autowired
	private StockReservationRepository reservations;
	@Autowired
	private InventoryHousekeeping housekeeping;

	@Test
	void v1StockBecomesOpeningBatchesWithTheSameTotals() throws Exception {
		Pharmacy p = activatedPharmacy("OPN");
		Long a = createProduct(p, unique("opa"), 7);
		Long b = createProduct(p, unique("opb"), 0);
		Long c = createProduct(p, unique("opc"), 12);

		Map<String, Object> result = post(ERP + "/inventory/activation", p.owner(), null);
		assertEquals(19, ((Number) result.get("units")).intValue(), result.toString());
		assertEquals(2, ((Number) result.get("batches")).intValue(), "no batch for a product with no stock");

		Map<Long, Integer> onHand = onHandByProduct(p);
		assertEquals(7, onHand.get(a));
		assertEquals(12, onHand.get(c));
		assertTrue(!onHand.containsKey(b) || onHand.get(b) == 0);
		for (Map<String, Object> batch : getList(ERP + "/inventory/batches", p.owner())) {
			assertTrue(String.valueOf(batch.get("batchNo")).startsWith("OPENING-"), batch.toString());
			assertEquals(Boolean.TRUE, batch.get("detailsIncomplete"), batch.toString());
		}
		// the storefront still sees the same quantity (v1 stock is now a projection)
		assertEquals(7, v1Quantity(p, a));
		assertEquals(12, v1Quantity(p, c));
		assertLedgerMatchesBalances(p.businessId());

		// a second activation is refused rather than doubling the stock
		assertEquals(409, status(HttpMethod.POST, ERP + "/inventory/activation", p.owner(), null));
	}

	@Test
	void fefoTakesTheEarliestExpiryAndNeverAnExpiredBatch() throws Exception {
		Pharmacy p = activatedPharmacy("FEFO");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("fefo"), 0);
		LocalDate today = LocalDate.now();
		receive(p, product, "LATE", today.plusYears(2), 5);
		receive(p, product, "SOON", today.plusMonths(3), 5);
		// the receipt API refuses a batch that has already expired; one can still exist (it expired on the shelf)
		assertEquals(400, status(HttpMethod.POST, ERP + "/inventory/receipts", p.owner(),
				receipt(product, "OLD", today.minusDays(1), 5)));
		ErpContextHolder.runAs(ErpContext.system(p.businessId(), p.businessId()),
				() -> inventory.receive(new BatchSpec(product, "OLD", null, today.minusDays(1), BigDecimal.ONE,
						BigDecimal.TEN, BigDecimal.TEN), 5, MovementType.RECEIPT, null, null, null));

		assertEquals(10, v1Quantity(p, product), "expired stock is not offered for sale");
		List<StockReservation> made = ErpContextHolder.callAs(ErpContext.system(p.businessId(), p.businessId()),
				() -> inventory.reserve(product, 7, 900_001L, Instant.now().plus(1, ChronoUnit.HOURS)));
		assertEquals(2, made.size());
		Map<Long, String> batchNo = batchNumbers(p);
		assertEquals("SOON", batchNo.get(made.get(0).getBatchId()));
		assertEquals(5, made.get(0).getQuantity());
		assertEquals("LATE", batchNo.get(made.get(1).getBatchId()));
		assertEquals(2, made.get(1).getQuantity());

		ErpException none = assertThrows(ErpException.class,
				() -> ErpContextHolder.callAs(ErpContext.system(p.businessId(), p.businessId()),
						() -> inventory.reserve(product, 4, 900_002L, null)));
		assertEquals(409, none.getStatus().value());
		assertEquals(3, v1Quantity(p, product));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void hundredOrdersForTenUnitsReserveExactlyTen() throws Exception {
		Pharmacy p = activatedPharmacy("RACE");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("race"), 0);
		receive(p, product, "R1", LocalDate.now().plusYears(1), 6);
		receive(p, product, "R2", LocalDate.now().plusYears(2), 4);

		int buyers = 100;
		CyclicBarrier together = new CyclicBarrier(buyers);
		List<Callable<Boolean>> orders = new ArrayList<>();
		for (int i = 0; i < buyers; i++) {
			long orderId = 800_000L + i;
			orders.add(() -> {
				together.await();
				try {
					ErpContextHolder.callAs(ErpContext.system(p.businessId(), p.businessId()),
							() -> inventory.reserve(product, 1, orderId, Instant.now().plus(1, ChronoUnit.HOURS)));
					return true;
				} catch (ErpException e) {
					return false;
				}
			});
		}
		int won = 0;
		try (ExecutorService pool = Executors.newFixedThreadPool(buyers)) {
			for (Future<Boolean> f : pool.invokeAll(orders)) {
				if (f.get()) {
					won++;
				}
			}
		}
		assertEquals(10, won);
		Map<String, Object> totals = jdbc.queryForMap("select sum(on_hand) on_hand, sum(reserved) reserved "
				+ "from lylac_erp.erp_inventory_balance where business_id = ? and product_id = ?", p.businessId(), product);
		assertEquals(10, ((Number) totals.get("on_hand")).intValue());
		assertEquals(10, ((Number) totals.get("reserved")).intValue());
		assertEquals(0, v1Quantity(p, product));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void releasingTwiceGivesTheStockBackOnce() throws Exception {
		Pharmacy p = activatedPharmacy("REL");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("rel"), 0);
		receive(p, product, "B1", LocalDate.now().plusYears(1), 5);
		ErpContext system = ErpContext.system(p.businessId(), p.businessId());
		StockReservation r = ErpContextHolder.callAs(system, () -> inventory.reserve(product, 3, 700_001L, null)).get(0);
		assertEquals(2, v1Quantity(p, product));

		ErpContextHolder.runAs(system, () -> inventory.release(reservations.findById(r.getId()).orElseThrow(), "test"));
		ErpContextHolder.runAs(system, () -> inventory.release(reservations.findById(r.getId()).orElseThrow(), "test"));

		assertEquals(5, v1Quantity(p, product));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_movement "
				+ "where business_id = ? and movement_type = 'RELEASE'", Integer.class, p.businessId()));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void anUnconfirmedOrderPastItsTimeoutIsCancelledAndItsStockReleased() throws Exception {
		Pharmacy p = activatedPharmacy("EXP");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		Long product = createProduct(p, unique("exp"), 0);
		receive(p, product, "E1", LocalDate.now().plusYears(1), 4);
		long orderId = checkout(p, product, 3);
		assertEquals(1, v1Quantity(p, product));

		int expired = housekeeping.expireReservations(Instant.now().plus(2, ChronoUnit.DAYS));
		assertTrue(expired >= 1);
		assertEquals(4, v1Quantity(p, product));
		assertEquals("CANCELED", orderStatus(p, orderId));
	}

	@Test
	void onlineOrderReservesAtCheckoutAndSellsAtDispatch() throws Exception {
		Pharmacy p = activatedPharmacy("ORD");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		Long product = createProduct(p, unique("ord"), 0);
		receive(p, product, "O1", LocalDate.now().plusYears(1), 5);

		long orderId = checkout(p, product, 2);
		List<Map<String, Object>> active = getList(ERP + "/inventory/reservations", p.owner());
		assertEquals(1, active.stream().filter(r -> ((Number) r.get("orderId")).longValue() == orderId).count());
		assertEquals(3, v1Quantity(p, product));

		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		Map<String, Object> confirmed = getList(ERP + "/inventory/reservations", p.owner()).stream()
				.filter(r -> ((Number) r.get("orderId")).longValue() == orderId).findFirst().orElseThrow();
		assertEquals(null, confirmed.get("expiresAt"), "a confirmed order no longer expires");

		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		assertEquals(3, onHandByProduct(p).get(product));
		assertEquals(3, v1Quantity(p, product));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_movement "
				+ "where business_id = ? and movement_type = 'SALE' and reference_id = ?", Integer.class,
				p.businessId(), orderId));

		// cancelled after it left the shelf: the units come back to quarantine, not to sale
		assertEquals(200, setOrderStatus(p, orderId, "CANCELED"));
		Map<String, Object> q = jdbc.queryForMap("select sum(on_hand) on_hand, sum(quarantined) quarantined "
				+ "from lylac_erp.erp_inventory_balance where business_id = ? and product_id = ?", p.businessId(), product);
		assertEquals(3, ((Number) q.get("on_hand")).intValue());
		assertEquals(2, ((Number) q.get("quarantined")).intValue());
		assertEquals(3, v1Quantity(p, product));

		// a second order, cancelled before dispatch, gives its reservation back
		long second = checkout(p, product, 1);
		assertEquals(2, v1Quantity(p, product));
		assertEquals(200, setOrderStatus(p, second, "CANCELED"));
		assertEquals(3, v1Quantity(p, product));

		// asking for more than the sellable stock is refused at checkout
		ResponseEntity<String> refused = checkoutResponse(p, product, 4);
		assertNotEquals(HttpStatus.OK, refused.getStatusCode(), refused.getBody());
		assertEquals(3, v1Quantity(p, product));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void anOnlineOrderSellsWholeStrips() throws Exception {
		Pharmacy p = activatedPharmacy("STRIP");
		String sku = unique("strip");
		Long product = createProduct(p, sku, 3);
		strip(p, product, 10);
		assertEquals(3, v1Quantity(p, product), "without batch inventory the shop keeps its own figure");
		// 3 strips at 25 become 30 tablets at 2.50, and the shop still offers 3
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		assertEquals(30, onHandByProduct(p).get(product));
		assertEquals(0, new java.math.BigDecimal("2.5").compareTo(jdbc.queryForObject(
				"select selling_price from lylac_erp.erp_inventory_batch where product_id = ?", java.math.BigDecimal.class, product)));
		assertEquals(3, v1Quantity(p, product));

		receive(p, product, "S1", LocalDate.now().plusYears(1), 5);
		assertEquals(3, v1Quantity(p, product), "five loose tablets are not a strip");
		// an import that counts the strips on offer leaves the loose tablets alone
		stockImport(p, sku, 3);
		assertEquals(35, onHandByProduct(p).get(product));

		long orderId = checkout(p, product, 2);
		assertEquals(20, reserved(p, product));
		assertEquals(1, v1Quantity(p, product));
		// the pack changing after the order changes neither its stock nor its bill
		Long unit = ((Number) getList(ERP + "/catalog/products/" + product + "/units", p.owner()).get(0).get("id")).longValue();
		// the online unit changes, so the shop price is given again (units plan, phase 1); it stays 25
		assertEquals(409, status(HttpMethod.DELETE, ERP + "/catalog/units/" + unit, p.owner(), null));
		assertEquals(200, status(HttpMethod.DELETE, ERP + "/catalog/units/" + unit + "?shopPrice=25", p.owner(), null));
		assertEquals(15, v1Quantity(p, product), "with no pack the shop sells tablets");
		strip(p, product, 5);
		assertEquals(3, v1Quantity(p, product));
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		assertEquals(15, onHandByProduct(p).get(product));
		assertEquals(0, new java.math.BigDecimal("50").compareTo(jdbc.queryForObject(
				"select sum(l.unit_price * l.quantity) from lylac_erp.erp_sales_invoice_line l where l.product_id = ?",
				java.math.BigDecimal.class, product)));

		assertNotEquals(HttpStatus.OK, checkoutResponse(p, product, 4).getStatusCode(), "15 tablets are 3 strips");
		stockImport(p, sku, 4);
		assertEquals(20, onHandByProduct(p).get(product));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void theBaseUnitOfStockIsRenamedOnlyWhenItsCountStaysRight() throws Exception {
		Pharmacy p = activatedPharmacy("BASE");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("base"), 0);
		String url = ERP + "/catalog/products/" + product + "/profile";
		put(url, p.owner(), Map.of("baseUnit", "STRIP"));
		receive(p, product, "B1", LocalDate.now().plusYears(1), 20);

		ResponseEntity<String> refused = exchange(HttpMethod.PUT, url, p.owner(), Map.of("baseUnit", "TABLET"), String.class);
		assertEquals(409, refused.getStatusCode().value());
		assertTrue(refused.getBody().contains("BASE_UNIT_HAS_STOCK"), refused.getBody());
		assertEquals("STRIP", put(url, p.owner(), Map.of("baseUnit", "strip", "reorderLevel", 3)).get("baseUnit"));
		assertEquals("TABLET", put(url, p.owner(), Map.of("baseUnit", "TABLET", "stockCountUnchanged", true)).get("baseUnit"));
	}

	@Test
	void aLargeCountDifferenceWaitsForAManager() throws Exception {
		Pharmacy p = activatedPharmacy("CNT");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("cnt"), 0);
		receive(p, product, "C1", LocalDate.now().plusYears(1), 100);

		Long pharmacistRole = roleId(p, "PHARMACIST");
		Employee pharmacist = addEmployee(p.businessId(), p.code());
		post(ERP + "/employees/assignments", p.owner(),
				Map.of("userId", pharmacist.userId(), "branchId", p.businessId(), "roleId", pharmacistRole));
		HttpHeaders staff = inBranch(pharmacist.headers(), p.businessId());

		// the business allows up to 50 units of difference without a manager; this count is 70 short
		Map<String, Object> count = post(ERP + "/inventory/counts", staff, Map.of("productIds", List.of(product),
				"reason", "Month end"));
		Long countId = ((Number) count.get("id")).longValue();
		@SuppressWarnings("unchecked")
		Long lineId = ((Number) ((List<Map<String, Object>>) count.get("lines")).get(0).get("id")).longValue();
		put(ERP + "/inventory/counts/" + countId + "/lines", staff, Map.of(String.valueOf(lineId), 30));
		Map<String, Object> pending = post(ERP + "/inventory/counts/" + countId + "/post", staff, null);
		assertEquals("PENDING_APPROVAL", pending.get("status"));
		assertEquals(100, onHandByProduct(p).get(product), "nothing changes until approved");
		assertEquals(403, status(HttpMethod.POST, ERP + "/inventory/counts/" + countId + "/post", staff, null));

		Map<String, Object> posted = post(ERP + "/inventory/counts/" + countId + "/post", p.owner(), null);
		assertEquals("POSTED", posted.get("status"));
		assertEquals(30, onHandByProduct(p).get(product));
		assertEquals(30, v1Quantity(p, product));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void aV1StockImportOnAnErpPharmacyBecomesAnAdjustment() throws Exception {
		Pharmacy p = activatedPharmacy("IMP");
		post(ERP + "/inventory/activation", p.owner(), null);
		String sku = unique("imp");
		Long product = createProduct(p, sku, 0);
		receive(p, product, "I1", LocalDate.now().plusMonths(6), 6);
		receive(p, product, "I2", LocalDate.now().plusYears(2), 4);
		ErpContextHolder.callAs(ErpContext.system(p.businessId(), p.businessId()),
				() -> inventory.reserve(product, 2, 600_001L, null));
		assertEquals(8, v1Quantity(p, product));

		// the pharmacy's system says 5 can be sold: 3 come off the batch expiring first, reservations stay
		ResponseEntity<String> r = exchange(HttpMethod.PUT, "/api/v1/private/store/" + p.code() + "/stock", p.owner(),
				"{\"items\":[{\"sku\":\"" + sku + "\",\"quantity\":5}]}", String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		assertEquals(5, v1Quantity(p, product));
		Map<String, Object> totals = jdbc.queryForMap("select sum(on_hand) on_hand, sum(reserved) reserved "
				+ "from lylac_erp.erp_inventory_balance where business_id = ? and product_id = ?", p.businessId(), product);
		assertEquals(7, ((Number) totals.get("on_hand")).intValue());
		assertEquals(2, ((Number) totals.get("reserved")).intValue());
		assertTrue(jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_movement where business_id = ? "
				+ "and movement_type = 'ADJUSTMENT' and reference_type = 'STOCK_IMPORT'", Integer.class, p.businessId()) > 0);

		// an import that raises stock tops up the batch expiring last
		r = exchange(HttpMethod.PUT, "/api/v1/private/store/" + p.code() + "/stock", p.owner(),
				"{\"items\":[{\"sku\":\"" + sku + "\",\"quantity\":9}]}", String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		assertEquals(9, v1Quantity(p, product));
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void theMovementLedgerCannotBeChanged() throws Exception {
		Pharmacy p = activatedPharmacy("LEDG");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("ledg"), 0);
		receive(p, product, "L1", LocalDate.now().plusYears(1), 3);
		assertThrows(Exception.class, () -> jdbc.update(
				"update lylac_erp.erp_inventory_movement set on_hand_change = 99 where business_id = ?", p.businessId()));
		assertThrows(Exception.class,
				() -> jdbc.update("delete from lylac_erp.erp_inventory_movement where business_id = ?", p.businessId()));
		// and the database refuses a negative balance whatever the code does
		assertThrows(Exception.class, () -> jdbc.update(
				"update lylac_erp.erp_inventory_balance set on_hand = -1 where business_id = ?", p.businessId()));
	}

	@Test
	void stockAndProductsOfAnotherBusinessAreNotFound() throws Exception {
		Pharmacy a = activatedPharmacy("ISOA");
		Pharmacy b = activatedPharmacy("ISOB");
		post(ERP + "/inventory/activation", a.owner(), null);
		post(ERP + "/inventory/activation", b.owner(), null);
		Long product = createProduct(a, unique("isoa"), 0);
		Map<String, Object> batch = receive(a, product, "A1", LocalDate.now().plusYears(1), 5);
		Long batchId = ((Number) batch.get("id")).longValue();

		assertEquals(404, status(HttpMethod.GET, ERP + "/catalog/products/" + product, b.owner(), null));
		assertEquals(404, status(HttpMethod.PUT, ERP + "/inventory/batches/" + batchId + "/status/QUARANTINED",
				b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, ERP + "/inventory/adjustments", b.owner(),
				Map.of("batchId", batchId, "quantity", -1, "reason", "theft")));
		assertEquals(404, status(HttpMethod.POST, ERP + "/inventory/receipts", b.owner(), receipt(product, "X1",
				LocalDate.now().plusYears(1), 5)));
		assertTrue(getList(ERP + "/inventory/batches", b.owner()).isEmpty());
		assertTrue(getList(ERP + "/inventory/stock", b.owner()).isEmpty());
		// the owner of A still sees it
		assertEquals(200, status(HttpMethod.GET, ERP + "/catalog/products/" + product, a.owner(), null));
		assertEquals(5, onHandByProduct(a).get(product));
	}

	@Test
	void packUnitsAndTheSharedMasterLink() throws Exception {
		Pharmacy p = activatedPharmacy("UNIT");
		Long product = createProduct(p, unique("unit"), 0);
		Map<String, Object> unit = post(ERP + "/catalog/products/" + product + "/units", p.owner(),
				Map.of("unitCode", "STRIP", "factor", 10, "barcode", "8901234567890", "sellable", true, "shopPrice", 250));
		assertEquals(10, ((Number) unit.get("factor")).intValue());
		assertEquals(400, status(HttpMethod.POST, ERP + "/catalog/products/" + product + "/units", p.owner(),
				Map.of("unitCode", "BOX", "factor", 0)));
		assertEquals(1, getList(ERP + "/catalog/products/" + product + "/units", p.owner()).size());

		Map<String, Object> profile = put(ERP + "/catalog/products/" + product + "/profile", p.owner(),
				Map.of("baseUnit", "TABLET", "looseSaleAllowed", true, "reorderLevel", 20));
		assertEquals("TABLET", profile.get("baseUnit"));
		assertEquals(20, ((Number) profile.get("reorderLevel")).intValue());

		// the shared master is the platform's; a pharmacy only links to it
		HttpHeaders admin = login("admin@lylac-one.com", "password");
		Map<String, Object> global = new HashMap<>();
		global.put("name", "Paracetamol 500 mg tablet");
		global.put("genericName", "Paracetamol");
		global.put("strength", "500 mg");
		global.put("hsnCode", "30049099");
		global.put("drugSchedule", "H");
		global.put("prescriptionRequired", true);
		Map<String, Object> created = post(ERP + "/platform/products", admin, global);
		Long globalId = ((Number) created.get("id")).longValue();
		// platform endpoints do not exist for a pharmacy's staff
		assertEquals(404, status(HttpMethod.POST, ERP + "/platform/products", p.owner(), global));

		Map<String, Object> linked = put(ERP + "/catalog/products/" + product + "/link", p.owner(),
				Map.of("globalProductId", globalId));
		assertEquals(globalId.intValue(), ((Number) linked.get("globalProductId")).intValue());
		// the master's schedule, HSN and prescription flag now apply to the store's product (D6)
		assertEquals("H", linked.get("drugSchedule"));
		assertEquals("30049099", linked.get("hsnCode"));
		assertEquals(Boolean.TRUE, linked.get("prescriptionRequired"));
	}

	// ---- units plan, phase 1 ----

	@Test
	void tenStripsReceivedAreTabletsAtTabletPrices() throws Exception {
		Pharmacy p = activatedPharmacy("U1RCV");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = createProduct(p, unique("rcv"), 0);
		put(ERP + "/catalog/products/" + product + "/profile", p.owner(), Map.of("baseUnit", "TABLET"));
		strip(p, product, 12);
		// worked example "Buy strips": 10 STRIP of 12, cost 84, MRP 120, typed for one strip
		Map<String, Object> body = new HashMap<>(receipt(product, "RS1", LocalDate.now().plusYears(1), 10));
		body.putAll(Map.of("unit", "STRIP", "purchaseCost", 84, "sellingPrice", 120, "mrp", 120));
		Map<String, Object> batch = post(ERP + "/inventory/receipts", p.owner(), body);
		assertEquals(120, ((Number) batch.get("onHand")).intValue(), batch.toString());
		Map<String, Object> saved = jdbc.queryForMap("select purchase_cost, selling_price, mrp from "
				+ "lylac_erp.erp_inventory_batch where product_id = ? and batch_no = 'RS1'", product);
		assertEquals(0, new BigDecimal("7.00").compareTo((BigDecimal) saved.get("purchase_cost")), saved.toString());
		assertEquals(0, new BigDecimal("10.00").compareTo((BigDecimal) saved.get("selling_price")), saved.toString());
		assertEquals(0, new BigDecimal("10.00").compareTo((BigDecimal) saved.get("mrp")), saved.toString());
		// with no unit the figures are for one tablet, as before
		receive(p, product, "RS2", LocalDate.now().plusYears(1), 5);
		assertEquals(125, onHandByProduct(p).get(product));
		assertEquals(400, status(HttpMethod.POST, ERP + "/inventory/receipts", p.owner(),
				Map.of("productId", product, "batchNo", "RS3", "expiryDate", LocalDate.now().plusYears(1).toString(),
						"quantity", 1, "unit", "CARTON", "purchaseCost", 1, "sellingPrice", 1, "mrp", 1)), "unknown unit");
		assertLedgerMatchesBalances(p.businessId());
	}

	@Test
	void aPackCannotTakeTheBaseUnitsNameNorTheBaseUnitAPacks() throws Exception {
		Pharmacy p = activatedPharmacy("U1CLS");
		Long product = createProduct(p, unique("cls"), 0);
		String units = ERP + "/catalog/products/" + product + "/units";
		put(ERP + "/catalog/products/" + product + "/profile", p.owner(), Map.of("baseUnit", "TABLET"));

		ResponseEntity<String> clash = exchange(HttpMethod.POST, units, p.owner(),
				Map.of("unitCode", "tablet", "factor", 10, "shopPrice", 50), String.class);
		assertEquals(409, clash.getStatusCode().value());
		assertTrue(clash.getBody().contains("UNIT_CLASH"), clash.getBody());
		// the factor-1 row that holds the product's own barcode keeps the base unit's name
		post(units, p.owner(), Map.of("unitCode", "TABLET", "factor", 1, "barcode", "89" + System.nanoTime()));
		strip(p, product, 10);
		ResponseEntity<String> base = exchange(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/profile",
				p.owner(), Map.of("baseUnit", "STRIP", "stockCountUnchanged", true), String.class);
		assertEquals(409, base.getStatusCode().value());
		assertTrue(base.getBody().contains("UNIT_CLASH"), base.getBody());
		assertEquals("TABLET", get(ERP + "/catalog/products/" + product, p.owner()).get("baseUnit"));

		// a barcode fits its 40-character column
		assertEquals(400, status(HttpMethod.POST, units, p.owner(),
				Map.of("unitCode", "BOX", "factor", 100, "sellable", false, "barcode", "1".repeat(41))));
		assertEquals(200, status(HttpMethod.POST, units, p.owner(),
				Map.of("unitCode", "BOX", "factor", 100, "sellable", false, "barcode", "2".repeat(40))));
	}

	@Test
	void aPackThatChangesWhatTheShopSellsWaitsForItsPrice() throws Exception {
		// worked example "Pack added later": a tablet priced 5, then STRIP = 12
		Pharmacy p = activatedPharmacy("U1ONL");
		Long product = createProduct(p, unique("onl"), 0);
		jdbc.update("update salesmanager.product_price set product_price_amount = 5 where product_avail_id in "
				+ "(select product_avail_id from salesmanager.product_availability where product_id = ?)", product);
		String units = ERP + "/catalog/products/" + product + "/units";
		put(ERP + "/catalog/products/" + product + "/profile", p.owner(), Map.of("baseUnit", "TABLET"));

		ResponseEntity<String> refused = exchange(HttpMethod.POST, units, p.owner(),
				Map.of("unitCode", "STRIP", "factor", 12), String.class);
		assertEquals(409, refused.getStatusCode().value());
		JsonNode error = JSON.readTree(refused.getBody());
		assertEquals("ONLINE_UNIT_CHANGES", error.get("code").asText());
		assertEquals("TABLET", error.get("details").get("oldUnit").asText());
		assertEquals("STRIP", error.get("details").get("newUnit").asText());
		assertEquals(12, error.get("details").get("newFactor").asInt());
		assertTrue(getList(units, p.owner()).isEmpty(), "nothing is saved");
		assertEquals(0, new BigDecimal("5").compareTo(shopPrice(p, product)));

		assertEquals(400, status(HttpMethod.POST, units, p.owner(),
				Map.of("unitCode", "STRIP", "factor", 12, "shopPrice", 60.005)), "paise only");
		post(units, p.owner(), Map.of("unitCode", "STRIP", "factor", 12, "shopPrice", 60));
		Map<String, Object> info = get(ERP + "/catalog/products/" + product, p.owner());
		assertEquals(12, ((Number) info.get("onlineFactor")).intValue());
		assertEquals(0, new BigDecimal("60").compareTo(shopPrice(p, product)));

		// a box with a strip, or a pack that is not sold, leaves the online unit and its price alone
		post(units, p.owner(), Map.of("unitCode", "BOX", "factor", 120));
		post(units, p.owner(), Map.of("unitCode", "CARTON", "factor", 1200, "sellable", false));
		assertEquals(0, new BigDecimal("60").compareTo(shopPrice(p, product)));

		// removing the strip makes the box the online unit
		Long strip = getList(units, p.owner()).stream().filter(u -> "STRIP".equals(u.get("unitCode")))
				.map(u -> ((Number) u.get("id")).longValue()).findFirst().orElseThrow();
		ResponseEntity<String> removed = exchange(HttpMethod.DELETE, ERP + "/catalog/units/" + strip, p.owner(), null,
				String.class);
		assertEquals(409, removed.getStatusCode().value());
		assertEquals("BOX", JSON.readTree(removed.getBody()).get("details").get("newUnit").asText());
		assertEquals(200, status(HttpMethod.DELETE, ERP + "/catalog/units/" + strip + "?shopPrice=600", p.owner(), null));
		assertEquals(120, ((Number) get(ERP + "/catalog/products/" + product, p.owner()).get("onlineFactor")).intValue());
		assertEquals(0, new BigDecimal("600").compareTo(shopPrice(p, product)));
	}

	@Test
	void aBaseUnitWithHistoryIsRenamedOnlyOnConfirmationEvenWithNoStock() throws Exception {
		Pharmacy p = activatedPharmacy("U1REN");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long sold = createProduct(p, unique("ren"), 0);
		Long drafted = createProduct(p, unique("rdr"), 0);
		Long fresh = createProduct(p, unique("rfr"), 0);
		for (Long id : List.of(sold, drafted, fresh)) {
			put(ERP + "/catalog/products/" + id + "/profile", p.owner(), Map.of("baseUnit", "STRIP"));
		}
		// stock came in and went out again: nothing is held, but a return would come back in strips
		Map<String, Object> batch = receive(p, sold, "H1", LocalDate.now().plusYears(1), 2);
		post(ERP + "/inventory/adjustments", p.owner(), Map.of("batchId", batch.get("id"), "quantity", -2,
				"reason", "damaged"));
		assertEquals(0, onHandByProduct(p).get(sold));
		ResponseEntity<String> refused = exchange(HttpMethod.PUT, ERP + "/catalog/products/" + sold + "/profile",
				p.owner(), Map.of("baseUnit", "TABLET"), String.class);
		assertEquals(409, refused.getStatusCode().value());
		assertTrue(refused.getBody().contains("BASE_UNIT_HAS_HISTORY"), refused.getBody());
		assertEquals("TABLET", put(ERP + "/catalog/products/" + sold + "/profile", p.owner(),
				Map.of("baseUnit", "TABLET", "stockCountUnchanged", true)).get("baseUnit"));

		// a draft bill keeps its quantities in strips
		Long supplier = ((Number) post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Agency " + unique("s"),
				"stateCode", "08", "paymentTermsDays", 30, "openingBalance", 0)).get("id")).longValue();
		post(ERP + "/purchasing/invoices", p.owner(), Map.of("supplierId", supplier, "supplierInvoiceNo", unique("d"),
				"invoiceDate", LocalDate.now().toString(), "roundOff", 0, "lines", List.of(Map.of("productId", drafted,
						"batchNo", "D1", "quantity", 3, "freeQuantity", 0, "rate", 10, "mrp", 20, "discountPercent", 0,
						"expiryDate", LocalDate.now().plusYears(1).toString()))));
		ResponseEntity<String> draft = exchange(HttpMethod.PUT, ERP + "/catalog/products/" + drafted + "/profile",
				p.owner(), Map.of("baseUnit", "TABLET"), String.class);
		assertEquals(409, draft.getStatusCode().value());
		assertTrue(draft.getBody().contains("BASE_UNIT_HAS_HISTORY"), draft.getBody());

		// a product nothing was ever counted in is renamed at once
		assertEquals("TABLET", put(ERP + "/catalog/products/" + fresh + "/profile", p.owner(),
				Map.of("baseUnit", "TABLET")).get("baseUnit"));
	}

	// ---- units plan, phase 2 ----

	@Test
	void aTabletASyrupAndATinAreEachSetUpInOneRequest() throws Exception {
		Pharmacy p = activatedPharmacy("U2SET");
		String products = ERP + "/catalog/products";
		// a box given in strips is saved as 120 tablets (worked example "Box of strips"); packs in any order
		Map<String, Object> tablet = post(products, p.owner(), newProduct(unique("tab"), "Dolo 650", Map.of(
				"baseUnit", "TABLET", "shopPrice", 120, "looseSaleAllowed", true, "reorderLevel", 24,
				"packs", List.of(Map.of("unitCode", "BOX", "contains", Map.of("unit", "STRIP", "quantity", 10)),
						Map.of("unitCode", "STRIP", "factor", 12, "barcode", "77" + System.nanoTime())))));
		Long tabletId = ((Number) tablet.get("productId")).longValue();
		assertEquals("STRIP", tablet.get("onlineUnit"));
		assertEquals(12, ((Number) tablet.get("onlineFactor")).intValue());
		assertEquals(Boolean.TRUE, tablet.get("looseSaleAllowed"));
		assertEquals(24, ((Number) tablet.get("reorderLevel")).intValue());
		assertEquals(0, new BigDecimal("120").compareTo(shopPrice(p, tabletId)));
		List<Map<String, Object>> packs = getList(products + "/" + tabletId + "/units", p.owner());
		assertEquals(List.of("STRIP", "BOX"), packs.stream().map(u -> u.get("unitCode")).toList());
		assertEquals(120, ((Number) packs.get(1).get("factor")).intValue());

		// worked example "Drops": a bottle with its content and no pack
		Map<String, Object> drops = post(products, p.owner(), newProduct(unique("drp"), "Otrivin drops", Map.of(
				"baseUnit", "BOTTLE", "shopPrice", 95, "contentQuantity", 10, "contentUnit", "ml")));
		assertEquals("BOTTLE", drops.get("onlineUnit"));
		assertEquals(1, ((Number) drops.get("onlineFactor")).intValue());
		assertEquals(0, new BigDecimal("10").compareTo(new BigDecimal(String.valueOf(drops.get("contentQuantity")))));
		assertEquals("ML", drops.get("contentUnit"));
		assertEquals(Boolean.FALSE, drops.get("looseSaleAllowed"), "loose sale is off unless asked for");

		// a tin of powder bought in cartons that are not sold as such
		Map<String, Object> tin = post(products, p.owner(), newProduct(unique("tin"), "Cerelac", Map.of(
				"baseUnit", "TIN", "shopPrice", 280, "contentQuantity", 300, "contentUnit", "G",
				"packs", List.of(Map.of("unitCode", "CARTON", "factor", 24, "sellable", false)))));
		assertEquals("TIN", tin.get("onlineUnit"));
		assertEquals(0, new BigDecimal("280").compareTo(shopPrice(p, ((Number) tin.get("productId")).longValue())));
	}

	@Test
	void unitsComeFromTheListAndContentIsBothOrNeither() throws Exception {
		Pharmacy p = activatedPharmacy("U2LST");
		String products = ERP + "/catalog/products";
		List<Map<String, Object>> codes = getList(ERP + "/catalog/unit-codes", p.owner());
		Map<String, Object> tabletCode = codes.stream().filter(c -> "TABLET".equals(c.get("code"))).findFirst().orElseThrow();
		assertEquals("TBS", tabletCode.get("gstCode"));
		assertEquals(Boolean.FALSE, tabletCode.get("gstCodeConfirmed"), "to be confirmed by a CA");
		assertEquals(Boolean.TRUE, codes.stream().filter(c -> "STRIP".equals(c.get("code"))).findFirst().orElseThrow().get("pack"));

		for (Map<String, Object> bad : List.<Map<String, Object>>of(Map.of("baseUnit", "TABS"),
				Map.of("baseUnit", "CARTON"), Map.of("packs", List.of(Map.of("unitCode", "TABS", "factor", 10))),
				Map.of("packs", List.of(Map.of("unitCode", "BOX", "contains", Map.of("unit", "STRIP", "quantity", 10)))),
				Map.of("packs", List.of(Map.of("unitCode", "STRIP", "factor", 1))),
				Map.of("packs", List.of(Map.of("unitCode", "STRIP", "factor", 10), Map.of("unitCode", "strip", "factor", 12))),
				Map.of("contentQuantity", 10), Map.of("contentQuantity", 10, "contentUnit", "OZ"),
				Map.of("contentQuantity", 0, "contentUnit", "ML"), Map.of("contentQuantity", 1.2345, "contentUnit", "ML"))) {
			Map<String, Object> in = new HashMap<>(newProduct(unique("bad"), "Bad", Map.of("baseUnit", "TABLET", "shopPrice", 5)));
			in.putAll(bad);
			assertEquals(400, status(HttpMethod.POST, products, p.owner(), in), bad.toString());
		}
		assertEquals(0, jdbc.queryForObject("select count(*) from salesmanager.product where merchant_id = ?", Integer.class,
				p.businessId()), "refused products leave nothing behind");

		Long id = createProduct(p, unique("cnt"), 0);
		String profile = products + "/" + id + "/profile";
		Map<String, Object> set = put(profile, p.owner(), Map.of("baseUnit", "BOTTLE", "contentQuantity", 100, "contentUnit", "ML"));
		assertEquals("ML", set.get("contentUnit"));
		assertEquals(400, status(HttpMethod.PUT, profile, p.owner(), Map.of("contentQuantity", 5)), "no unit");
		assertEquals(400, status(HttpMethod.PUT, profile, p.owner(), Map.of("baseUnit", "TABS")), "not on the list");
		Map<String, Object> cleared = put(profile, p.owner(), Map.of("contentUnit", ""));
		assertEquals(null, cleared.get("contentUnit"));
		assertEquals(null, cleared.get("contentQuantity"));
		assertEquals(400, status(HttpMethod.POST, products + "/" + id + "/units", p.owner(),
				Map.of("unitCode", "TABS", "factor", 10, "shopPrice", 9)), "a new pack comes from the list");
		assertEquals(400, status(HttpMethod.POST, products + "/" + id + "/units", p.owner(),
				Map.of("unitCode", "PIECE", "factor", 1)), "a unit of one is the base unit itself");
	}

	@Test
	void aPackIsChangedButNeverResizedAndTheBaseUnitTakesItsBarcodeAlong() throws Exception {
		Pharmacy p = activatedPharmacy("U2EDT");
		Long id = createProduct(p, unique("edt"), 0);
		String units = ERP + "/catalog/products/" + id + "/units";
		put(ERP + "/catalog/products/" + id + "/profile", p.owner(), Map.of("baseUnit", "UNIT"));
		String own = "66" + System.nanoTime();
		post(units, p.owner(), Map.of("unitCode", "UNIT", "factor", 1, "barcode", own));
		strip(p, id, 10);
		// a box given as 10 strips is 100 base units
		Map<String, Object> box = post(units, p.owner(), Map.of("unitCode", "BOX", "contains",
				Map.of("unit", "STRIP", "quantity", 10)));
		assertEquals(100, ((Number) box.get("factor")).intValue());
		assertEquals(400, status(HttpMethod.POST, units, p.owner(), Map.of("unitCode", "CARTON", "contains",
				Map.of("unit", "TIN", "quantity", 2))), "holds a unit the product does not have");
		Long boxId = ((Number) box.get("id")).longValue();

		Map<String, Object> changed = put(ERP + "/catalog/units/" + boxId, p.owner(), Map.of("barcode", "55" + System.nanoTime()));
		assertTrue(String.valueOf(changed.get("barcode")).startsWith("55"));
		assertEquals(400, status(HttpMethod.PUT, ERP + "/catalog/units/" + boxId, p.owner(), Map.of("factor", 120)),
				"remove the pack and add it again");
		Long stripId = getList(units, p.owner()).stream().filter(u -> "STRIP".equals(u.get("unitCode")))
				.map(u -> ((Number) u.get("id")).longValue()).findFirst().orElseThrow();
		ResponseEntity<String> unsold = exchange(HttpMethod.PUT, ERP + "/catalog/units/" + stripId, p.owner(),
				Map.of("sellable", false), String.class);
		assertEquals(409, unsold.getStatusCode().value());
		assertTrue(unsold.getBody().contains("ONLINE_UNIT_CHANGES"), unsold.getBody());
		assertEquals(Boolean.FALSE, put(ERP + "/catalog/units/" + stripId, p.owner(), Map.of("sellable", false,
				"shopPrice", 240)).get("sellable"));
		assertEquals(100, ((Number) get(ERP + "/catalog/products/" + id, p.owner()).get("onlineFactor")).intValue());

		// the factor-1 row carries the base unit's name, so a rename takes it along
		put(ERP + "/catalog/products/" + id + "/profile", p.owner(), Map.of("baseUnit", "TABLET"));
		Map<String, Object> ownRow = getList(units, p.owner()).stream().filter(u -> own.equals(u.get("barcode"))).findFirst()
				.orElseThrow();
		assertEquals("TABLET", ownRow.get("unitCode"));
	}

	// ---- units plan, phase 3 ----

	@Test
	void everyStockViewCarriesTheBaseUnitAndThePacks() throws Exception {
		Pharmacy p = activatedPharmacy("UVW");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		Long product = createProduct(p, unique("uvw"), 0);
		put(ERP + "/catalog/products/" + product + "/profile", p.owner(), Map.of("baseUnit", "TABLET", "reorderLevel", 20));
		strip(p, product, 10);
		receive(p, product, "UV1", LocalDate.now().plusDays(20), 103);
		List<Map<String, Object>> packs = List.of(Map.of("unitCode", "STRIP", "factor", 10));

		Map<String, Object> stock = getList(ERP + "/inventory/stock", p.owner()).stream()
				.filter(r -> product.equals(((Number) r.get("productId")).longValue())).findFirst().orElseThrow();
		assertEquals(103, ((Number) stock.get("onHand")).intValue(), "quantities stay in base units");
		assertUnits(stock, packs);
		Map<String, Object> batch = getList(ERP + "/inventory/batches", p.owner()).get(0);
		assertUnits(batch, packs);
		Long batchId = ((Number) batch.get("id")).longValue();

		Map<String, Object> adjusted = post(ERP + "/inventory/adjustments", p.owner(), Map.of("batchId", batchId,
				"quantity", -3, "reasonCode", "DAMAGE", "expectedOnHand", 103, "idempotencyKey", unique("k")));
		assertUnits(adjusted, packs);
		getList(ERP + "/inventory/movements", p.owner()).forEach(m -> assertUnits(m, packs));

		long orderId = checkout(p, product, 1);
		Map<String, Object> hold = getList(ERP + "/inventory/reservations", p.owner()).stream()
				.filter(r -> ((Number) r.get("orderId")).longValue() == orderId).findFirst().orElseThrow();
		assertEquals(10, ((Number) hold.get("quantity")).intValue(), "one strip online holds ten tablets");
		assertUnits(hold, packs);

		Map<String, Object> count = post(ERP + "/inventory/counts", p.owner(), Map.of("productIds", List.of(product),
				"reason", "Units"));
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> countLines = (List<Map<String, Object>>) count.get("lines");
		assertUnits(countLines.get(0), packs);
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> reopened = (List<Map<String, Object>>) get(ERP + "/inventory/counts/" + count.get("id"),
				p.owner()).get("lines");
		assertUnits(reopened.get(0), packs);

		assertUnits(getList(ERP + "/inventory/expiry/batches", p.owner()).get(0), packs);
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> report = (List<Map<String, Object>>) get(ERP + "/inventory/expiry", p.owner()).get("rows");
		assertUnits(report.get(0), packs);
	}

	private static void assertUnits(Map<String, Object> row, List<Map<String, Object>> packs) {
		assertEquals("TABLET", row.get("baseUnit"), row.toString());
		assertEquals(packs, row.get("packs"), row.toString());
	}

	// ---- helpers ----

	/** Adds a sellable strip, keeping the shop price as it is: from now on it is the price of one strip. */
	private void strip(Pharmacy p, Long product, int factor) {
		post(ERP + "/catalog/products/" + product + "/units", p.owner(), Map.of("unitCode", "STRIP", "factor", factor,
				"shopPrice", shopPrice(p, product)));
	}

	private static Map<String, Object> newProduct(String sku, String name, Map<String, Object> more) {
		Map<String, Object> in = new HashMap<>(Map.of("sku", sku, "name", name, "hsnCode", "30049099", "gstRate", 12));
		in.putAll(more);
		return in;
	}

	private BigDecimal shopPrice(Pharmacy p, Long product) {
		return new BigDecimal(String.valueOf(get(ERP + "/catalog/products/" + product, p.owner()).get("price")));
	}

	private void stockImport(Pharmacy p, String sku, int quantity) {
		ResponseEntity<String> r = exchange(HttpMethod.PUT, "/api/v1/private/store/" + p.code() + "/stock", p.owner(),
				"{\"items\":[{\"sku\":\"" + sku + "\",\"quantity\":" + quantity + "}]}", String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private int reserved(Pharmacy p, Long product) {
		return jdbc.queryForObject("select sum(reserved) from lylac_erp.erp_inventory_balance where business_id = ? "
				+ "and product_id = ?", Integer.class, p.businessId(), product);
	}

	private Long createProduct(Pharmacy p, String sku, int quantity) throws Exception {
		Map<String, Object> product = new HashMap<>();
		product.put("sku", sku);
		product.put("available", true);
		product.put("visible", true);
		product.put("price", 25);
		product.put("quantity", quantity);
		product.put("descriptions", List.of(Map.of("language", "en", "name", "Medicine " + sku)));
		product.put("inventory", Map.of("sku", sku, "quantity", quantity,
				"price", Map.of("defaultPrice", true, "price", 25)));
		product.put("productSpecifications", Map.of("manufacturer", "DEFAULT"));
		ResponseEntity<String> r = exchange(HttpMethod.POST, "/api/v1/private/product?store=" + p.code(), p.owner(),
				product, String.class);
		assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private Map<String, Object> receipt(Long product, String batchNo, LocalDate expiry, int quantity) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", batchNo);
		body.put("expiryDate", expiry.toString());
		body.put("quantity", quantity);
		body.put("purchaseCost", 2);
		body.put("sellingPrice", 3);
		body.put("mrp", 3.5);
		return body;
	}

	private Map<String, Object> receive(Pharmacy p, Long product, String batchNo, LocalDate expiry, int quantity) {
		return post(ERP + "/inventory/receipts", p.owner(), receipt(product, batchNo, expiry, quantity));
	}

	private Map<String, Object> put(String url, HttpHeaders headers, Object body) {
		ResponseEntity<String> r = exchange(HttpMethod.PUT, url, headers, body, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readValue(r.getBody(), Map.class);
	}

	private Map<Long, Integer> onHandByProduct(Pharmacy p) {
		Map<Long, Integer> out = new HashMap<>();
		jdbc.query("select product_id, sum(on_hand) q from lylac_erp.erp_inventory_balance where business_id = ? "
				+ "group by product_id", rs -> {
					out.put(rs.getLong(1), rs.getInt(2));
				}, p.businessId());
		return out;
	}

	private Map<Long, String> batchNumbers(Pharmacy p) {
		Map<Long, String> out = new HashMap<>();
		jdbc.query("select id, batch_no from lylac_erp.erp_inventory_batch where business_id = ?", rs -> {
			out.put(rs.getLong(1), rs.getString(2));
		}, p.businessId());
		return out;
	}

	private int v1Quantity(Pharmacy p, Long product) {
		return jdbc.queryForObject("select coalesce(max(quantity), 0) from salesmanager.product_availability "
				+ "where product_id = ? and (merchant_id = ? or merchant_id is null)", Integer.class, product, p.businessId());
	}

	/** Every balance equals the sum of its batch's movements (plan, phase 2 acceptance). */
	private void assertLedgerMatchesBalances(Integer businessId) {
		List<Map<String, Object>> wrong = jdbc.queryForList("select b.batch_id, b.on_hand, b.reserved, b.quarantined, "
				+ "coalesce(sum(m.on_hand_change),0) mo, coalesce(sum(m.reserved_change),0) mr, "
				+ "coalesce(sum(m.quarantined_change),0) mq from lylac_erp.erp_inventory_balance b "
				+ "left join lylac_erp.erp_inventory_movement m on m.batch_id = b.batch_id where b.business_id = ? "
				+ "group by b.batch_id, b.on_hand, b.reserved, b.quarantined "
				+ "having b.on_hand <> coalesce(sum(m.on_hand_change),0) or b.reserved <> coalesce(sum(m.reserved_change),0) "
				+ "or b.quarantined <> coalesce(sum(m.quarantined_change),0)", businessId);
		assertTrue(wrong.isEmpty(), wrong.toString());
	}

	private Long roleId(Pharmacy p, String code) {
		return getList(ERP + "/roles", p.owner()).stream().filter(r -> code.equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();
	}

	private void configureCod(Pharmacy p) {
		String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/modules/payment?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, p.owner()), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private long checkout(Pharmacy p, Long product, int quantity) throws Exception {
		ResponseEntity<String> r = checkoutResponse(p, product, quantity);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private ResponseEntity<String> checkoutResponse(Pharmacy p, Long product, int quantity) throws Exception {
		String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class,
				product);
		HttpHeaders json = new HttpHeaders();
		json.setContentType(MediaType.APPLICATION_JSON);
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":" + Math.min(quantity, 1) + "}", json),
				String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		String code = JSON.readTree(cart.getBody()).get("code").asText();
		if (quantity > 1) {
			// the cart refuses more than the stock (QA-BUG-012), so raise the line after adding it
			jdbc.update("update salesmanager.shopping_cart_item set quantity = ? where shp_cart_id = "
					+ "(select shp_cart_id from salesmanager.shopping_cart where shp_cart_code = ?)", quantity, code);
		}
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + code + "?store=" + p.code(), String.class)
				.getBody());
		String order = "{\"customer\":{\"emailAddress\":\"" + unique("buyer") + "@orders.test\",\"firstName\":\"Neha\","
				+ "\"lastName\":\"Jain\",\"billing\":{\"firstName\":\"Neha\",\"lastName\":\"Jain\",\"address\":\"5 Sardarpura\","
				+ "\"city\":\"Jodhpur\",\"postalCode\":\"342003\",\"country\":\"IN\",\"stateProvince\":\"RJ\","
				+ "\"phone\":\"9000000002\"}},\"currency\":\"INR\",\"payment\":{\"paymentModule\":\"cod\","
				+ "\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\""
				+ total.get("total").asText() + "\"}}";
		return rest.exchange("/api/v1/cart/" + code + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(order, json), String.class);
	}

	private int setOrderStatus(Pharmacy p, long orderId, String status) {
		ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
				HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", p.owner()), String.class);
		return r.getStatusCode().value();
	}

	private String orderStatus(Pharmacy p, long orderId) {
		return jdbc.queryForObject("select order_status from salesmanager.orders where order_id = ?", String.class,
				orderId);
	}
}
