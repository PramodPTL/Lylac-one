package com.lylac.erp.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.PackAmounts;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.application.ProductUnits;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.inventory.application.InventoryActivationService;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.application.StockCountService;
import com.lylac.erp.inventory.domain.AdjustmentReason;
import com.lylac.erp.inventory.domain.BatchStatus;
import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.InventoryMovement;
import com.lylac.erp.inventory.domain.ReservationStatus;
import com.lylac.erp.inventory.domain.StockCount;
import com.lylac.erp.inventory.domain.StockReservation;
import com.lylac.erp.inventory.infrastructure.InventoryBalanceRepository;
import com.lylac.erp.inventory.infrastructure.InventoryBatchRepository;
import com.lylac.erp.inventory.infrastructure.InventoryMovementRepository;
import com.lylac.erp.inventory.infrastructure.StockReservationRepository;
import com.lylac.erp.organisation.application.OrganisationService;

/** Batch inventory of the request's branch (plan V2.4 to V2.11). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/inventory")
@RequiresFeature(ErpFeatures.INVENTORY)
@RequiresErpPermission(ErpPermissions.INVENTORY_VIEW)
public class InventoryApi {

	private final InventoryBatchRepository batches;
	private final InventoryBalanceRepository balances;
	private final InventoryMovementRepository movements;
	private final StockReservationRepository reservations;
	private final InventoryService inventory;
	private final StockCountService counts;
	private final InventoryActivationService activation;
	private final CatalogService catalog;
	private final OrganisationService organisation;
	private final AuditService audit;
	private final com.lylac.erp.inventory.application.ExpiryService expiry;

	public InventoryApi(InventoryBatchRepository batches, InventoryBalanceRepository balances,
			InventoryMovementRepository movements, StockReservationRepository reservations, InventoryService inventory,
			StockCountService counts, InventoryActivationService activation, CatalogService catalog,
			OrganisationService organisation, AuditService audit,
			com.lylac.erp.inventory.application.ExpiryService expiry) {
		this.expiry = expiry;
		this.batches = batches;
		this.balances = balances;
		this.movements = movements;
		this.reservations = reservations;
		this.inventory = inventory;
		this.counts = counts;
		this.activation = activation;
		this.catalog = catalog;
		this.organisation = organisation;
		this.audit = audit;
	}

	public record BatchView(Long id, Long productId, String productName, String batchNo, LocalDate mfgDate,
			LocalDate expiryDate, BigDecimal purchaseCost, BigDecimal sellingPrice, BigDecimal mrp, String status,
			String expiryState, boolean detailsIncomplete, int onHand, int reserved, int quarantined, int available,
			String baseUnit, List<ProductUnits.Pack> packs) {
	}

	/** Every quantity of these views is in base units; {@code baseUnit} and {@code packs} say how to show it. */
	public record StockRow(Long productId, String sku, String name, int onHand, int reserved, int quarantined,
			int available, int reorderLevel, boolean lowStock, String drugSchedule, String baseUnit,
			List<ProductUnits.Pack> packs) {
	}

	public record MovementView(Long id, Instant at, Long batchId, Long productId, String type, int onHandChange,
			int reservedChange, int quarantinedChange, int onHandAfter, String referenceType, Long referenceId,
			String reason, String baseUnit, List<ProductUnits.Pack> packs) {
		static MovementView of(InventoryMovement m, ProductUnits u) {
			return new MovementView(m.getId(), m.getCreatedAt(), m.getBatchId(), m.getProductId(), m.getType().name(),
					m.getOnHandChange(), m.getReservedChange(), m.getQuarantinedChange(), m.getOnHandAfter(),
					m.getReferenceType(), m.getReferenceId(), m.getReason(), u.baseUnit(), u.packs());
		}
	}

	/** {@code quantity}, {@code purchaseCost}, {@code sellingPrice} and {@code mrp} are for one {@code unit} (the base unit when none). */
	public record ReceiptRequest(Long productId, String batchNo, LocalDate mfgDate, LocalDate expiryDate,
			BigDecimal purchaseCost, BigDecimal sellingPrice, BigDecimal mrp, int quantity, String unit) {
	}

	/**
	 * A change of {@code quantity} units (below 0 to remove). {@code reasonCode} with an optional {@code note},
	 * or a free {@code reason}. {@code expectedOnHand} is the quantity the person saw.
	 */
	public record AdjustmentRequest(Long batchId, int quantity, String reason, AdjustmentReason reasonCode, String note,
			Integer expectedOnHand, String idempotencyKey, com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc openingItc) {
	}

	/** Why a batch is set aside or put back on sale. */
	public record StatusRequest(String reason) {
	}

	public record BatchChange(String batchNo, LocalDate mfgDate, LocalDate expiryDate, BigDecimal purchaseCost,
			BigDecimal sellingPrice, BigDecimal mrp) {
	}

	public record CountView(Long id, String number, String status, String reason, Instant createdAt, Instant postedAt,
			List<CountLineView> lines) {
	}

	public record CountLineView(Long id, Long productId, String productName, Long batchId, String batchNo,
			int systemQuantity, Integer countedQuantity, int variance, String baseUnit, List<ProductUnits.Pack> packs) {
	}

	public record ReservationView(Long id, Long orderId, Long productId, Long batchId, int quantity, String status,
			Instant expiresAt, String baseUnit, List<ProductUnits.Pack> packs) {
		static ReservationView of(StockReservation r, ProductUnits u) {
			return new ReservationView(r.getId(), r.getOrderId(), r.getProductId(), r.getBatchId(), r.getQuantity(),
					r.getStatus().name(), r.getExpiresAt(), u.baseUnit(), u.packs());
		}
	}

	private static ProductUnits unitsOf(Map<Long, ProductUnits> units, Long productId) {
		return units.getOrDefault(productId, ProductUnits.NONE);
	}

	/** Stock per product in the branch: on hand, reserved, quarantined, sellable available. */
	@GetMapping("/stock")
	@Transactional(readOnly = true)
	public List<StockRow> stock(@RequestParam(required = false) String q,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		ErpContext c = ErpContextHolder.current();
		Map<Long, Object[]> totals = new HashMap<>();
		for (Object[] t : balances.totalsByProduct(c.businessId(), c.branchId(), LocalDate.now())) {
			totals.put((Long) t[0], t);
		}
		List<StockRow> rows = new ArrayList<>();
		// Lylac-One (ADR 0050): a page of products (200 by default, as before) with the total header
		org.springframework.data.domain.Page<ProductInfo> products = catalog.page(c.businessId(), List.of(c.branchId()), q,
				com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction), 200);
		com.lylac.erp.common.web.ErpPaging.total(response, products.getTotalElements());
		Map<Long, ProductUnits> units = catalog.unitsOf(c.businessId(),
				products.getContent().stream().map(ProductInfo::productId).toList());
		for (ProductInfo p : products.getContent()) {
			Object[] t = totals.get(p.productId());
			int onHand = t == null ? 0 : ((Number) t[1]).intValue();
			int reserved = t == null ? 0 : ((Number) t[2]).intValue();
			int quarantined = t == null ? 0 : ((Number) t[3]).intValue();
			int available = t == null ? 0 : ((Number) t[4]).intValue();
			rows.add(new StockRow(p.productId(), p.sku(), p.name(), onHand, reserved, quarantined, available,
					p.reorderLevel(), available <= p.reorderLevel(), p.drugSchedule(), p.baseUnit(),
					unitsOf(units, p.productId()).packs()));
		}
		return rows;
	}

	@GetMapping("/batches")
	@Transactional(readOnly = true)
	public List<BatchView> batches(@RequestParam(required = false) Long productId,
			@RequestParam(required = false) BatchStatus status, @RequestParam(required = false) Integer expiringInDays,
			@RequestParam(required = false) String q, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		ErpContext c = ErpContextHolder.current();
		LocalDate before = expiringInDays == null ? LocalDate.of(9999, 12, 31) : LocalDate.now().plusDays(expiringInDays + 1L);
		// Lylac-One (ADR 0050): a page (500 by default, as before), soonest expiry first by default, total in the header
		String batchNo = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
		org.springframework.data.domain.Page<InventoryBatch> found = batches.pageBefore(c.businessId(), c.branchId(), productId, status, before, batchNo,
				com.lylac.erp.common.web.ErpPaging.pageable(com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction), 500, BATCH_SORTS));
		return views(c, com.lylac.erp.common.web.ErpPaging.respond(found, response));
	}

	private static final int SUGGESTIONS = 10;

	/** Earlier batches of one product in the branch for the batch field of a bill; the exact number comes first. */
	@GetMapping("/batches/suggestions")
	@Transactional(readOnly = true)
	public List<BatchView> batchSuggestions(@RequestParam Long productId, @RequestParam(required = false) String q) {
		ErpContext c = ErpContextHolder.current();
		String text = q == null ? "" : q.trim().toUpperCase(java.util.Locale.ROOT);
		return views(c, batches.suggest(c.businessId(), c.branchId(), productId, text, PageRequest.of(0, SUGGESTIONS)));
	}

	/** Sort keys of the batch list (ADR 0050); the default is the soonest expiry first. */
	static final com.lylac.erp.common.web.ErpPaging.Sorts BATCH_SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("expiry", org.springframework.data.domain.Sort.Direction.ASC, "expiryDate")
			.and("batch", "batchNo").and("product", "productId").and("id", "id");

	@GetMapping("/movements")
	@Transactional(readOnly = true)
	public List<MovementView> movements(@RequestParam(required = false) Long productId,
			@RequestParam(required = false) Long batchId,
			@RequestParam(required = false) com.lylac.erp.inventory.domain.MovementType type, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		ErpContext c = ErpContextHolder.current();
		List<InventoryMovement> found = com.lylac.erp.common.web.ErpPaging.respond(movements.page(c.businessId(), c.branchId(), productId, batchId, type,
				com.lylac.erp.common.web.ErpPaging.pageable(com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction), 100,
						com.lylac.erp.common.web.ErpPaging.Sorts.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id"))), response);
		Map<Long, ProductUnits> units = catalog.unitsOf(c.businessId(), found.stream().map(InventoryMovement::getProductId).toList());
		return found.stream().map(m -> MovementView.of(m, unitsOf(units, m.getProductId()))).toList();
	}

	@GetMapping("/reservations")
	@Transactional(readOnly = true)
	public List<ReservationView> reservations(@RequestParam(defaultValue = "ACTIVE") ReservationStatus status,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		ErpContext c = ErpContextHolder.current();
		List<StockReservation> found = com.lylac.erp.common.web.ErpPaging.respond(reservations.findByBusinessIdAndBranchIdAndStatus(c.businessId(), c.branchId(), status,
				com.lylac.erp.common.web.ErpPaging.pageable(com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction), 200,
						com.lylac.erp.common.web.ErpPaging.Sorts.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id").and("expires", "expiresAt"))), response);
		Map<Long, ProductUnits> units = catalog.unitsOf(c.businessId(), found.stream().map(StockReservation::getProductId).toList());
		return found.stream().map(r -> ReservationView.of(r, unitsOf(units, r.getProductId()))).toList();
	}

	/** Switches the business from v1 stock to batch inventory (plan V2.7). */
	@PostMapping("/activation")
	@RequiresErpPermission(ErpPermissions.CONFIG_MANAGE)
	public InventoryActivationService.ActivationResult activate() {
		return activation.activate();
	}

	/**
	 * Receives stock into a batch outside a purchase (opening balances during setup). Purchases (phase 5)
	 * receive through the purchase invoice instead.
	 */
	@PostMapping("/receipts")
	@RequiresErpPermission(ErpPermissions.INVENTORY_ADJUST)
	public BatchView receive(@RequestBody ReceiptRequest r,
			@RequestHeader(value = "Idempotency-Key", required = false) String key) {
		ErpContext c = ErpContextHolder.current();
		requireErpInventory(c);
		if (r.expiryDate() != null && r.expiryDate().isBefore(LocalDate.now())) {
			throw ErpException.invalid("This batch has already expired; it cannot be received for sale");
		}
		if (r.quantity() <= 0) {
			throw ErpException.invalid("Quantity must be more than 0");
		}
		// the quantity and the three prices are for one of the unit typed, and convert together (units plan rule 3)
		PackAmounts typed = PackAmounts.of(catalog.factor(c.businessId(), r.productId(), r.unit()), r.quantity(),
				r.purchaseCost(), r.mrp(), r.sellingPrice());
		InventoryMovement m = inventory.receive(new InventoryService.BatchSpec(r.productId(), r.batchNo(), r.mfgDate(),
				r.expiryDate(), typed.cost(), typed.sellingPrice(), typed.mrp()), typed.quantity(),
				com.lylac.erp.inventory.domain.MovementType.RECEIPT, "RECEIPT", null, key);
		return views(c, List.of(inventory.requireBatch(c.businessId(), m.getBatchId()))).get(0);
	}

	@PostMapping("/adjustments")
	@RequiresErpPermission(ErpPermissions.INVENTORY_ADJUST)
	public MovementView adjust(@RequestBody AdjustmentRequest r,
			@RequestHeader(value = "Idempotency-Key", required = false) String key) {
		ErpContext c = ErpContextHolder.current();
		requireErpInventory(c);
		if (r.batchId() == null || r.quantity() == 0) {
			throw ErpException.invalid("batchId and a quantity other than 0 are required");
		}
		if (r.idempotencyKey() != null && r.idempotencyKey().length() > 80) {
			throw ErpException.invalid("idempotencyKey can have up to 80 characters");
		}
		String reason = r.reasonCode() != null ? r.reasonCode().with(r.note()) : r.reason();
		String once = r.idempotencyKey() == null || r.idempotencyKey().isBlank() ? key : "adjust:" + r.idempotencyKey().trim();
		InventoryMovement m = counts.adjust(r.batchId(), r.quantity(), reason, r.expectedOnHand(), once, r.reasonCode(),
				r.openingItc());
		return MovementView.of(m, unitsOf(catalog.unitsOf(c.businessId(), List.of(m.getProductId())), m.getProductId()));
	}

	/** Completes or corrects a batch's details (opening batches, plan V2.7). Quantities never change here. */
	@PutMapping("/batches/{id}")
	@RequiresErpPermission(ErpPermissions.INVENTORY_ADJUST)
	@Transactional
	public BatchView updateBatch(@PathVariable Long id, @RequestBody BatchChange change) {
		ErpContext c = ErpContextHolder.current();
		InventoryBatch b = inventory.requireBatch(c.businessId(), id);
		if (!b.getBranchId().equals(c.branchId())) {
			throw ErpException.notFound("Batch");
		}
		Map<String, Object> before = Map.of("batchNo", b.getBatchNo(), "mrp", b.getMrp(),
				"expiry", String.valueOf(b.getExpiryDate()));
		if (change.batchNo() != null && !change.batchNo().isBlank()) {
			String no = change.batchNo().trim().toUpperCase();
			if (!no.equals(b.getBatchNo()) && batches.findByBusinessIdAndBranchIdAndProductIdAndBatchNo(c.businessId(),
					c.branchId(), b.getProductId(), no).isPresent()) {
				throw ErpException.conflict("DUPLICATE", "This batch number exists for the product");
			}
			b.setBatchNo(no);
		}
		if (change.mfgDate() != null) {
			b.setMfgDate(change.mfgDate());
		}
		if (change.expiryDate() != null) {
			b.setExpiryDate(change.expiryDate());
		}
		if (change.purchaseCost() != null) {
			if (change.purchaseCost().signum() < 0) {
				throw ErpException.invalid("Cost cannot be negative");
			}
			inventory.correctCost(b, change.purchaseCost());
		}
		if (change.mrp() != null) {
			b.setMrp(change.mrp());
		}
		if (change.sellingPrice() != null) {
			b.setSellingPrice(change.sellingPrice());
		}
		if (b.getMrp().signum() > 0 && b.getSellingPrice().compareTo(b.getMrp()) > 0) {
			throw ErpException.invalid("Selling price cannot be above MRP");
		}
		if (b.getMfgDate() != null && b.getExpiryDate() != null && !b.getExpiryDate().isAfter(b.getMfgDate())) {
			throw ErpException.invalid("Expiry must be after the manufacturing date");
		}
		b.setDetailsIncomplete(b.getExpiryDate() == null || b.getBatchNo().startsWith("OPENING-"));
		audit.record("InventoryBatch", id, "UPDATE", before, Map.of("batchNo", b.getBatchNo(), "mrp", b.getMrp(),
				"expiry", String.valueOf(b.getExpiryDate())));
		inventory.refreshProjection(c.businessId(), b.getBranchId(), b.getProductId());
		return views(c, List.of(b)).get(0);
	}

	/** Sets a batch aside (quarantine, recall), which needs a reason, or puts it back on sale. */
	@PutMapping("/batches/{id}/status/{status}")
	@RequiresErpPermission(ErpPermissions.INVENTORY_APPROVE)
	@Transactional
	public BatchView setStatus(@PathVariable Long id, @PathVariable BatchStatus status,
			@RequestBody(required = false) StatusRequest request) {
		if (status == BatchStatus.WRITTEN_OFF) {
			throw ErpException.invalid("Write-offs go through the expiry write-off, not a status change");
		}
		ErpContext c = ErpContextHolder.current();
		InventoryBatch found = inventory.requireBatch(c.businessId(), id);
		if (!found.getBranchId().equals(c.branchId())) {
			throw ErpException.notFound("Batch");
		}
		String reason = request == null || request.reason() == null ? "" : request.reason().trim();
		if (reason.isEmpty() && status != BatchStatus.ACTIVE) {
			throw ErpException.invalid("A reason is required to set a batch aside");
		}
		if (reason.length() > 300) {
			throw ErpException.invalid("The reason can have up to 300 characters");
		}
		BatchStatus before = found.getStatus();
		if (before == BatchStatus.WRITTEN_OFF) {
			throw ErpException.conflict("WRITTEN_OFF", "Batch " + found.getBatchNo() + " was written off");
		}
		InventoryBatch b = inventory.setStatus(id, status);
		audit.record("InventoryBatch", id, "STATUS", Map.of("status", before.name()),
				Map.of("status", status.name(), "reason", reason));
		return views(c, List.of(b)).get(0);
	}

	@GetMapping("/counts")
	public List<CountView> counts(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(counts.page(com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, null, direction)), response).stream()
				.map(c -> new CountView(c.getId(), c.getNumber(), c.getStatus(), c.getReason(), c.getCreatedAt(),
						c.getPostedAt(), List.of())).toList();
	}

	@GetMapping("/counts/{id}")
	@Transactional(readOnly = true)
	public CountView count(@PathVariable Long id) {
		return countView(counts.get(id));
	}

	@PostMapping("/counts")
	@RequiresErpPermission(ErpPermissions.INVENTORY_COUNT)
	@Transactional
	public CountView startCount(@RequestBody Map<String, Object> body) {
		requireErpInventory(ErpContextHolder.current());
		@SuppressWarnings("unchecked")
		List<Number> ids = (List<Number>) body.getOrDefault("productIds", List.of());
		return countView(counts.start(ids.stream().map(Number::longValue).toList(), (String) body.get("reason")));
	}

	@PutMapping("/counts/{id}/lines")
	@RequiresErpPermission(ErpPermissions.INVENTORY_COUNT)
	@Transactional
	public CountView enter(@PathVariable Long id, @RequestBody Map<String, Integer> countedByLine) {
		Map<Long, Integer> parsed = countedByLine.entrySet().stream()
				.collect(Collectors.toMap(e -> Long.valueOf(e.getKey()), Map.Entry::getValue));
		return countView(counts.enter(id, parsed));
	}

	@PostMapping("/counts/{id}/post")
	@RequiresErpPermission(ErpPermissions.INVENTORY_COUNT)
	@Transactional
	public CountView post(@PathVariable Long id) {
		return countView(counts.post(id));
	}

	@PostMapping("/counts/{id}/cancel")
	@RequiresErpPermission(ErpPermissions.INVENTORY_COUNT)
	@Transactional
	public CountView cancel(@PathVariable Long id) {
		return countView(counts.cancel(id));
	}

	private void requireErpInventory(ErpContext c) {
		if (!organisation.requireSettings(c.businessId()).isErpInventoryActive()) {
			throw ErpException.conflict("ERP_INVENTORY_OFF", "Switch on batch inventory first");
		}
	}

	private CountView countView(StockCount count) {
		ErpContext c = ErpContextHolder.current();
		Map<Long, InventoryBatch> byId = batches.findByBusinessIdAndIdIn(c.businessId(),
				count.getLines().stream().map(l -> l.getBatchId()).toList()).stream()
				.collect(Collectors.toMap(InventoryBatch::getId, Function.identity()));
		Map<Long, String> names = names(c, count.getLines().stream().map(l -> l.getProductId()).distinct().toList());
		Map<Long, ProductUnits> units = catalog.unitsOf(c.businessId(), names.keySet());
		return new CountView(count.getId(), count.getNumber(), count.getStatus(), count.getReason(),
				count.getCreatedAt(), count.getPostedAt(),
				count.getLines().stream().map(l -> new CountLineView(l.getId(), l.getProductId(),
						names.get(l.getProductId()), l.getBatchId(),
						byId.containsKey(l.getBatchId()) ? byId.get(l.getBatchId()).getBatchNo() : null,
						l.getSystemQuantity(), l.getCountedQuantity(), l.variance(), unitsOf(units, l.getProductId()).baseUnit(),
						unitsOf(units, l.getProductId()).packs())).toList());
	}

	private List<BatchView> views(ErpContext c, List<InventoryBatch> list) {
		Map<Long, InventoryBalance> byBatch = balances
				.findByBusinessIdAndBatchIdIn(c.businessId(), list.stream().map(InventoryBatch::getId).toList()).stream()
				.collect(Collectors.toMap(InventoryBalance::getBatchId, Function.identity()));
		Map<Long, String> names = names(c, list.stream().map(InventoryBatch::getProductId).distinct().toList());
		Map<Long, ProductUnits> units = catalog.unitsOf(c.businessId(), names.keySet());
		int alertDays = organisation.requireSettings(c.businessId()).getExpiryAlertDays();
		LocalDate today = LocalDate.now();
		List<BatchView> views = new ArrayList<>();
		for (InventoryBatch b : list) {
			InventoryBalance bal = byBatch.get(b.getId());
			String state = b.getExpiryDate() == null ? "UNKNOWN"
					: b.isExpiredOn(today) ? "EXPIRED"
							: b.getExpiryDate().isBefore(today.plusDays(alertDays)) ? "NEAR_EXPIRY" : "OK";
			views.add(new BatchView(b.getId(), b.getProductId(), names.get(b.getProductId()), b.getBatchNo(),
					b.getMfgDate(), b.getExpiryDate(), b.getPurchaseCost(), b.getSellingPrice(), b.getMrp(),
					b.getStatus().name(), state, b.isDetailsIncomplete(), bal.getOnHand(), bal.getReserved(),
					bal.getQuarantined(), b.isSellableOn(today) ? bal.available() : 0,
					unitsOf(units, b.getProductId()).baseUnit(), unitsOf(units, b.getProductId()).packs()));
		}
		return views;
	}

	private Map<Long, String> names(ErpContext c, List<Long> productIds) {
		Map<Long, String> names = new HashMap<>();
		for (Long id : productIds) {
			try {
				names.put(id, catalog.product(c.businessId(), id).name());
			} catch (ErpException e) {
				names.put(id, "#" + id);
			}
		}
		return names;
	}

	/** {@code openingItc}: the input tax credit taken on opening stock, which has no purchase bill (GST fix plan E1). */
	public record WriteOffRequest(Long batchId, String reason, com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc openingItc) {
	}

	/**
	 * One day's scan: batches and value only. The units columns of the scan add up different products (tablets and
	 * bottles), so they are not shown (units plan, phase 3).
	 */
	public record AlertView(LocalDate scanDate, int windowDays, int nearBatches, BigDecimal nearValue,
			int expiredBatches, BigDecimal expiredValue) {
	}

	/** Near-expiry and expired stock of the branch at cost (plan V8.1); the window defaults to the business's setting. */
	@GetMapping("/expiry")
	public com.lylac.erp.inventory.application.ExpiryService.ExpiryReport expiry(@RequestParam(required = false) Integer days,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate asOf) {
		return expiry.report(days, asOf);
	}

	/** One page of the branch's stock with an expiry date, soonest first by default (ADR 0050, 0052). */
	@GetMapping("/expiry/batches")
	public List<com.lylac.erp.inventory.application.ExpiryService.ExpiryRow> expiryBatches(
			@RequestParam(required = false) String q, @RequestParam(required = false) String status,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) Long supplierId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) String sort, @RequestParam(required = false) String direction,
			jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(expiry.page(q, status, from, to, supplierId,
				com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction)), response);
	}

	/** Totals of expired and soon expiring stock at cost, for the business's alert window. */
	@GetMapping("/expiry/summary")
	public com.lylac.erp.inventory.application.ExpiryService.ExpirySummary expirySummary() {
		return expiry.summary();
	}

	/** The daily scan's results for the branch, newest first. */
	@GetMapping("/expiry/alerts")
	public List<AlertView> expiryAlerts() {
		return expiry.alerts().stream().map(a -> new AlertView(a.getScanDate(), a.getWindowDays(), a.getNearBatches(),
				a.getNearValue(), a.getExpiredBatches(), a.getExpiredValue())).toList();
	}

	/** Writes an expired batch off (plan V8.2): stock to zero, cost to expired and damaged stock. */
	@PostMapping("/expiry/write-off")
	@RequiresErpPermission(ErpPermissions.INVENTORY_ADJUST)
	public BatchView writeOff(@RequestBody WriteOffRequest r) {
		ErpContext c = ErpContextHolder.current();
		requireErpInventory(c);
		return views(c, List.of(expiry.writeOff(r.batchId(), r.reason(), r.openingItc()))).get(0);
	}
}
