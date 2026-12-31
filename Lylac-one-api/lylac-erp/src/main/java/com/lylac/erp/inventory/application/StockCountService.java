package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.InventoryMovement;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.domain.StockCount;
import com.lylac.erp.inventory.domain.StockCountLine;
import com.lylac.erp.inventory.infrastructure.InventoryBalanceRepository;
import com.lylac.erp.inventory.infrastructure.InventoryBatchRepository;
import com.lylac.erp.inventory.infrastructure.StockCountRepository;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.OrganisationService;

/**
 * Physical counts and adjustments (plan V2.9, V2.10). A count snapshots batches, takes counted
 * quantities, then posts one adjustment movement per variance. Variances above the business's limit
 * need inventory.approve; without it the count waits for approval. The v1 stock import becomes a
 * count of available quantities (ADR 0029).
 */
@Service
public class StockCountService {

	private final com.lylac.erp.purchasing.application.ItcReversalService itc;

	private final StockCountRepository counts;
	private final InventoryBatchRepository batches;
	private final InventoryBalanceRepository balances;
	private final InventoryService inventory;
	private final CatalogService catalog;
	private final NumberingService numbering;
	private final OrganisationService organisation;
	private final AuditService audit;

	public StockCountService(StockCountRepository counts, InventoryBatchRepository batches,
			InventoryBalanceRepository balances, InventoryService inventory, CatalogService catalog,
			NumberingService numbering, OrganisationService organisation, AuditService audit,
			com.lylac.erp.purchasing.application.ItcReversalService itc) {
		this.itc = itc;
		this.counts = counts;
		this.batches = batches;
		this.balances = balances;
		this.inventory = inventory;
		this.catalog = catalog;
		this.numbering = numbering;
		this.organisation = organisation;
		this.audit = audit;
	}

	/** Starts a count of the given products (all products with batches when empty) in the context's branch. */
	@Transactional
	public StockCount start(List<Long> productIds, String reason) {
		ErpContext c = ErpContextHolder.current();
		StockCount count = new StockCount();
		count.setBusinessId(c.businessId());
		count.setBranchId(c.branchId());
		count.setNumber(numbering.next("SC", LocalDate.now()));
		count.setReason(reason);
		count.setCreatedBy(c.userId());
		List<InventoryBatch> list = batches.list(c.businessId(), c.branchId(), null, null, null,
				PageRequest.of(0, 5000));
		Set<Long> wanted = productIds == null ? Set.of() : Set.copyOf(productIds);
		List<InventoryBatch> chosen = list.stream().filter(b -> wanted.isEmpty() || wanted.contains(b.getProductId()))
				.toList();
		if (chosen.isEmpty()) {
			throw ErpException.invalid("No batches to count");
		}
		Map<Long, InventoryBalance> byBatch = balanceMap(c, chosen);
		for (InventoryBatch b : chosen) {
			count.addLine(b.getProductId(), b.getId(), byBatch.get(b.getId()).getOnHand());
		}
		count = counts.save(count);
		audit.record("StockCount", count.getId(), "START", null, Map.of("lines", count.getLines().size()));
		return count;
	}

	@Transactional
	public StockCount enter(Long countId, Map<Long, Integer> countedByLine) {
		StockCount count = open(countId);
		for (StockCountLine line : count.getLines()) {
			Integer counted = countedByLine.get(line.getId());
			if (counted != null) {
				if (counted < 0) {
					throw ErpException.invalid("A counted quantity cannot be negative");
				}
				line.setCountedQuantity(counted);
			}
		}
		return count;
	}

	/** Posts the count, or puts it in PENDING_APPROVAL when a variance is over the limit and the user lacks approval. */
	@Transactional
	public StockCount post(Long countId) {
		ErpContext c = ErpContextHolder.current();
		StockCount count = counts.findByBusinessIdAndId(c.businessId(), countId)
				.filter(x -> x.getBranchId().equals(c.branchId())).orElseThrow(() -> ErpException.notFound("Stock count"));
		if (!StockCount.DRAFT.equals(count.getStatus()) && !StockCount.PENDING_APPROVAL.equals(count.getStatus())) {
			throw ErpException.conflict("NOT_OPEN", "The count is " + count.getStatus());
		}
		if (StockCount.PENDING_APPROVAL.equals(count.getStatus()) && !c.has(ErpPermissions.INVENTORY_APPROVE)) {
			throw ErpException.forbidden("This count waits for a manager's approval");
		}
		int limit = organisation.requireSettings(c.businessId()).getCountVarianceLimit();
		boolean large = count.getLines().stream().anyMatch(l -> Math.abs(l.variance()) > limit);
		if (large && !c.has(ErpPermissions.INVENTORY_APPROVE)) {
			count.setStatus(StockCount.PENDING_APPROVAL);
			audit.record("StockCount", count.getId(), "NEEDS_APPROVAL", null, Map.of("limit", limit));
			return count;
		}
		for (StockCountLine line : count.getLines()) {
			if (line.variance() != 0) {
				inventory.change(line.getBatchId(), MovementType.ADJUSTMENT, line.variance(), 0, "STOCK_COUNT",
						count.getId(), "count:" + count.getId() + ":" + line.getId(), "Count " + count.getNumber());
			}
		}
		count.posted(c.userId());
		audit.record("StockCount", count.getId(), "POST", null, Map.of("number", count.getNumber()));
		return count;
	}

	@Transactional
	public StockCount cancel(Long countId) {
		StockCount count = open(countId);
		count.setStatus(StockCount.CANCELLED);
		audit.record("StockCount", countId, "CANCEL", null, null);
		return count;
	}

	/**
	 * A manual adjustment of one batch with a reason (plan V2.10). Changes above the variance limit
	 * need inventory.approve. The balance, the movement and the audit record are saved together or not
	 * at all; a repeated key changes nothing. With {@code expectedOnHand}, stock that has moved since the
	 * person looked refuses the change.
	 */
	@Transactional
	public InventoryMovement adjust(Long batchId, int quantity, String reason, Integer expectedOnHand,
			String idempotencyKey) {
		return adjust(batchId, quantity, reason, expectedOnHand, idempotencyKey, null, null);
	}

	/**
	 * As above. Stock taken out as damaged, expired, lost or stolen also gives back its input tax credit (GST fix
	 * plan E1), once per stock change; opening stock needs {@code openingItc}.
	 */
	@Transactional
	public InventoryMovement adjust(Long batchId, int quantity, String reason, Integer expectedOnHand,
			String idempotencyKey, com.lylac.erp.inventory.domain.AdjustmentReason code,
			com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc openingItc) {
		ErpContext c = ErpContextHolder.current();
		if (reason == null || reason.isBlank()) {
			throw ErpException.invalid("A reason is required for an adjustment");
		}
		int limit = organisation.requireSettings(c.businessId()).getCountVarianceLimit();
		if (Math.abs(quantity) > limit && !c.has(ErpPermissions.INVENTORY_APPROVE)) {
			throw ErpException.forbidden("An adjustment over " + limit + " units needs a manager");
		}
		Optional<InventoryMovement> made = inventory.made(idempotencyKey);
		if (made.isPresent()) {
			InventoryMovement m = made.get();
			if (!m.getBatchId().equals(batchId) || m.getOnHandChange() != quantity) {
				throw ErpException.conflict("KEY_USED", "This key was used for another stock change");
			}
			return m;
		}
		InventoryMovement m = inventory.change(batchId, MovementType.ADJUSTMENT, quantity, 0, "ADJUSTMENT", null,
				idempotencyKey, reason.trim(), expectedOnHand);
		String lossReason = quantity >= 0 || code == null ? null : switch (code) {
		case DAMAGE -> com.lylac.erp.purchasing.application.ItcReversalService.DAMAGED;
		case EXPIRED -> com.lylac.erp.purchasing.application.ItcReversalService.EXPIRED;
		case LOST -> com.lylac.erp.purchasing.application.ItcReversalService.LOST;
		case STOLEN -> com.lylac.erp.purchasing.application.ItcReversalService.STOLEN;
		default -> null;
		};
		if (lossReason != null) {
			itc.reverse(c.businessId(), c.branchId(), batchId, -quantity, lossReason, "INVENTORY_MOVEMENT", m.getId(),
					"movement:" + m.getId(), openingItc, java.time.LocalDate.now());
		}
		audit.record("InventoryBatch", batchId, "ADJUST", Map.of("onHand", m.getOnHandAfter() - quantity),
				Map.of("onHand", m.getOnHandAfter(), "change", quantity, "reason", reason.trim()));
		return m;
	}

	/**
	 * Sets the sellable available quantity of a product in the context's branch (the v1 stock import on
	 * ERP inventory): increases go to the batch expiring last (or a new "IMPORT" batch), decreases come
	 * off FEFO order.
	 */
	@Transactional
	public void setAvailable(Long productId, int targetAvailable, String reason) {
		ErpContext c = ErpContextHolder.current();
		long current = inventory.available(c.businessId(), c.branchId(), productId);
		long delta = targetAvailable - current;
		if (delta == 0) {
			return;
		}
		LocalDate today = LocalDate.now();
		List<InventoryBatch> sellable = batches
				.findByBusinessIdAndBranchIdAndProductIdOrderByExpiryDateAscIdAsc(c.businessId(), c.branchId(), productId)
				.stream().filter(b -> b.isSellableOn(today)).sorted(FefoAllocator.ORDER).toList();
		if (delta > 0) {
			if (sellable.isEmpty()) {
				var info = catalog.product(c.businessId(), productId);
				BigDecimal price = info.price() == null ? BigDecimal.ZERO : info.basePrice();
				inventory.receive(new InventoryService.BatchSpec(productId, "IMPORT", null, null, BigDecimal.ZERO, price,
						price), (int) delta, MovementType.ADJUSTMENT, "STOCK_IMPORT", null, null);
				return;
			}
			InventoryBatch last = sellable.get(sellable.size() - 1);
			inventory.change(last.getId(), MovementType.ADJUSTMENT, (int) delta, 0, "STOCK_IMPORT", null, null, reason);
			return;
		}
		long toRemove = -delta;
		Map<Long, InventoryBalance> byBatch = balanceMap(c, sellable);
		for (InventoryBatch b : sellable) {
			if (toRemove == 0) {
				break;
			}
			int take = (int) Math.min(toRemove, byBatch.get(b.getId()).available());
			if (take > 0) {
				inventory.change(b.getId(), MovementType.ADJUSTMENT, -take, 0, "STOCK_IMPORT", null, null, reason);
				toRemove -= take;
			}
		}
	}

	/** One page of the branch's stock counts, newest first by default (100 a page). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<StockCount> page(com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		return counts.findByBusinessIdAndBranchId(c.businessId(), c.branchId(), com.lylac.erp.common.web.ErpPaging.pageable(request, 100,
				com.lylac.erp.common.web.ErpPaging.Sorts.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id").and("number", "number")));
	}

	@Transactional(readOnly = true)
	public List<StockCount> list() {
		ErpContext c = ErpContextHolder.current();
		return counts.findByBusinessIdAndBranchIdOrderByIdDesc(c.businessId(), c.branchId(), PageRequest.of(0, 100));
	}

	@Transactional(readOnly = true)
	public StockCount get(Long id) {
		ErpContext c = ErpContextHolder.current();
		StockCount count = counts.findByBusinessIdAndId(c.businessId(), id)
				.filter(x -> x.getBranchId().equals(c.branchId())).orElseThrow(() -> ErpException.notFound("Stock count"));
		count.getLines().size();
		return count;
	}

	private StockCount open(Long id) {
		StockCount count = get(id);
		if (!StockCount.DRAFT.equals(count.getStatus())) {
			throw ErpException.conflict("NOT_OPEN", "The count is " + count.getStatus());
		}
		return count;
	}

	private Map<Long, InventoryBalance> balanceMap(ErpContext c, List<InventoryBatch> list) {
		return balances.findByBusinessIdAndBatchIdIn(c.businessId(), list.stream().map(InventoryBatch::getId).toList())
				.stream().collect(java.util.stream.Collectors.toMap(InventoryBalance::getBatchId, b -> b));
	}

	static Comparator<InventoryBatch> fefo() {
		return FefoAllocator.ORDER;
	}
}
