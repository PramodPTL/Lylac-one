package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.inventory.domain.BatchStatus;
import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.InventoryMovement;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.domain.ReservationStatus;
import com.lylac.erp.inventory.domain.StockReservation;
import com.lylac.erp.inventory.infrastructure.InventoryBalanceRepository;
import com.lylac.erp.inventory.infrastructure.InventoryBatchRepository;
import com.lylac.erp.inventory.infrastructure.InventoryMovementRepository;
import com.lylac.erp.inventory.infrastructure.StockReservationRepository;

/**
 * The only writer of stock balances (plan V2.5, baseline 13.2): every change is a movement in the
 * caller's transaction, balances are locked in batch id order, and a repeated idempotency key changes
 * nothing (baseline 13.12). After each change the product's v1 stock quantity is refreshed as a
 * projection of what can be sold, so the storefront keeps working unchanged (ADR 0029).
 */
@Service
public class InventoryService {

	/** What a receipt creates or tops up. Prices are per base unit. */
	public record BatchSpec(Long productId, String batchNo, LocalDate mfgDate, LocalDate expiryDate,
			BigDecimal purchaseCost, BigDecimal sellingPrice, BigDecimal mrp) {
	}

	/** What a branch can sell of a product now, and the batch it is sold from first. */
	public record SaleStock(long available, InventoryBatch next) {
	}

	/** The batches a sale would take from (none when there is not enough) and what could be sold in all. */
	public record SalePreview(List<FefoAllocator.Pick> picks, long available) {
	}

	private final InventoryBatchRepository batches;
	private final InventoryBalanceRepository balances;
	private final InventoryMovementRepository movements;
	private final StockReservationRepository reservations;
	private final CatalogService catalog;
	private final ObjectProvider<StockValueListener> valueListeners;

	public InventoryService(InventoryBatchRepository batches, InventoryBalanceRepository balances,
			InventoryMovementRepository movements, StockReservationRepository reservations, CatalogService catalog,
			ObjectProvider<StockValueListener> valueListeners) {
		this.batches = batches;
		this.balances = balances;
		this.movements = movements;
		this.reservations = reservations;
		this.catalog = catalog;
		this.valueListeners = valueListeners;
	}

	private static ErpContext ctx() {
		return ErpContextHolder.current();
	}

	/** Puts stock into a batch of the context's branch, creating the batch when its number is new. */
	@Transactional
	public InventoryMovement receive(BatchSpec spec, int quantity, MovementType type, String referenceType,
			Long referenceId, String idempotencyKey) {
		ErpContext c = ctx();
		Optional<InventoryMovement> done = replay(c, idempotencyKey);
		if (done.isPresent()) {
			return done.get();
		}
		if (quantity <= 0) {
			throw ErpException.invalid("Quantity received must be more than 0");
		}
		catalog.product(c.businessId(), spec.productId());
		InventoryBatch batch = batch(c, spec);
		InventoryBalance balance = balances.lockByBatchIds(c.businessId(), List.of(batch.getId())).get(0);
		BigDecimal cost = spec.purchaseCost() == null ? nz(batch.getPurchaseCost()) : spec.purchaseCost();
		int heldBefore = balance.getOnHand() + balance.getQuarantined();
		BigDecimal costBefore = nz(batch.getPurchaseCost());
		BigDecimal costAfter = costBefore;
		if (cost.compareTo(costBefore) != 0) {
			// the same batch bought again at another cost: the batch carries the weighted average (D25)
			BigDecimal value = costBefore.multiply(BigDecimal.valueOf(heldBefore)).add(cost.multiply(BigDecimal.valueOf(quantity)));
			costAfter = value.divide(BigDecimal.valueOf(heldBefore + quantity), 4, java.math.RoundingMode.HALF_UP);
		}
		InventoryMovement m = apply(c, batch, balance, type, quantity, 0, 0, referenceType, referenceId,
				idempotencyKey, null, costBefore, costAfter);
		batch.setPurchaseCost(costAfter);
		refreshProjection(c.businessId(), batch.getBranchId(), batch.getProductId());
		return m;
	}

	/**
	 * A change of one batch's balance: on hand and quarantined deltas (reserved changes only through
	 * reservations). Used by issues, adjustments, write-offs, returns and restocking.
	 */
	@Transactional
	public InventoryMovement change(Long batchId, MovementType type, int onHandDelta, int quarantinedDelta,
			String referenceType, Long referenceId, String idempotencyKey, String reason) {
		return change(batchId, type, onHandDelta, quarantinedDelta, referenceType, referenceId, idempotencyKey, reason, null);
	}

	/**
	 * As above, for a change worked out from a quantity a person saw: when {@code expectedOnHand} is given and
	 * the locked balance holds another quantity, nothing changes and the answer is 409 STOCK_CHANGED.
	 */
	@Transactional
	public InventoryMovement change(Long batchId, MovementType type, int onHandDelta, int quarantinedDelta,
			String referenceType, Long referenceId, String idempotencyKey, String reason, Integer expectedOnHand) {
		ErpContext c = ctx();
		Optional<InventoryMovement> done = replay(c, idempotencyKey);
		if (done.isPresent()) {
			return done.get();
		}
		if (onHandDelta == 0 && quarantinedDelta == 0) {
			throw ErpException.invalid("A stock change must change something");
		}
		InventoryBatch batch = branchBatch(c, batchId);
		InventoryBalance balance = balances.lockByBatchIds(c.businessId(), List.of(batchId)).get(0);
		if (expectedOnHand != null && expectedOnHand != balance.getOnHand()) {
			throw ErpException.conflict("STOCK_CHANGED", "Batch " + batch.getBatchNo() + " now holds " + balance.getOnHand()
					+ " units; check the change and save it again");
		}
		if (onHandDelta < 0 && type == MovementType.SALE && !batch.isSellableOn(LocalDate.now())) {
			throw ErpException.conflict("NOT_SELLABLE", "Batch " + batch.getBatchNo() + " is expired or blocked");
		}
		InventoryMovement m = apply(c, batch, balance, type, onHandDelta, 0, quarantinedDelta, referenceType,
				referenceId, idempotencyKey, reason);
		refreshProjection(c.businessId(), batch.getBranchId(), batch.getProductId());
		return m;
	}

	/**
	 * Sells from FEFO batches (or a chosen batch) for a counter sale: returns the picks made. Expired
	 * or blocked batches are never used, even when chosen.
	 */
	@Transactional
	public List<FefoAllocator.Pick> issueFefo(Long productId, int quantity, Long chosenBatchId, MovementType type,
			String referenceType, Long referenceId, String keyPrefix) {
		ErpContext c = ctx();
		if (quantity <= 0) {
			throw ErpException.invalid("Quantity must be more than 0");
		}
		List<InventoryBalance> locked = balances.lockProduct(c.businessId(), c.branchId(), productId);
		Map<Long, InventoryBatch> byId = batches
				.findByBusinessIdAndIdIn(c.businessId(), locked.stream().map(InventoryBalance::getBatchId).toList())
				.stream().collect(Collectors.toMap(InventoryBatch::getId, Function.identity()));
		List<FefoAllocator.Candidate> candidates = new ArrayList<>();
		for (InventoryBalance b : locked) {
			if (chosenBatchId == null || chosenBatchId.equals(b.getBatchId())) {
				candidates.add(new FefoAllocator.Candidate(byId.get(b.getBatchId()), b));
			}
		}
		List<FefoAllocator.Pick> picks = FefoAllocator.allocate(candidates, quantity, LocalDate.now());
		if (picks.isEmpty()) {
			throw ErpException.conflict("INSUFFICIENT_STOCK",
					"Not enough sellable stock of " + catalog.product(c.businessId(), productId).name());
		}
		for (FefoAllocator.Pick p : picks) {
			apply(c, p.batch(), p.balance(), type, -p.quantity(), 0, 0, referenceType, referenceId,
					keyPrefix == null ? null : keyPrefix + ":" + p.batch().getId(), null);
		}
		refreshProjection(c.businessId(), c.branchId(), productId);
		return picks;
	}

	/**
	 * How {@code quantity} units leaving a batch split between on hand (first) and quarantine, checked
	 * against what the batch holds and has not reserved.
	 */
	@Transactional(readOnly = true)
	public int[] heldSplit(Integer businessId, Long batchId, int quantity) {
		InventoryBalance b = balances.findByBusinessIdAndBatchIdIn(businessId, List.of(batchId)).stream().findFirst()
				.orElseThrow(() -> ErpException.notFound("Batch"));
		int free = b.getOnHand() - b.getReserved();
		if (quantity > free + b.getQuarantined()) {
			throw ErpException.conflict("NOT_ENOUGH", "The batch holds only " + (free + b.getQuarantined()) + " units to send back");
		}
		int fromOnHand = Math.min(quantity, Math.max(free, 0));
		return new int[] { fromOnHand, quantity - fromOnHand };
	}

	/** The FEFO picks a sale of {@code quantity} would make now, without moving stock (counter price preview). */
	@Transactional(readOnly = true)
	public SalePreview previewFefo(Long productId, int quantity, Long chosenBatchId) {
		ErpContext c = ctx();
		List<InventoryBalance> rows = balances.ofProduct(c.businessId(), c.branchId(), productId);
		Map<Long, InventoryBatch> byId = batches
				.findByBusinessIdAndIdIn(c.businessId(), rows.stream().map(InventoryBalance::getBatchId).toList())
				.stream().collect(Collectors.toMap(InventoryBatch::getId, Function.identity()));
		List<FefoAllocator.Candidate> candidates = new ArrayList<>();
		for (InventoryBalance b : rows) {
			if (chosenBatchId == null || chosenBatchId.equals(b.getBatchId())) {
				candidates.add(new FefoAllocator.Candidate(byId.get(b.getBatchId()), b));
			}
		}
		LocalDate today = LocalDate.now();
		long available = candidates.stream().filter(x -> x.batch().isSellableOn(today))
				.mapToLong(x -> x.balance().available()).sum();
		return new SalePreview(FefoAllocator.allocate(candidates, quantity, today), available);
	}

	/** Sellable stock of several products in one query; a product with nothing to sell is not in the map. */
	@Transactional(readOnly = true)
	public Map<Long, SaleStock> saleStock(Integer businessId, Integer branchId, Collection<Long> productIds) {
		Map<Long, SaleStock> stock = new HashMap<>();
		if (productIds.isEmpty()) {
			return stock;
		}
		for (Object[] row : balances.sellableBatches(businessId, branchId, productIds, LocalDate.now())) {
			InventoryBatch batch = (InventoryBatch) row[0];
			stock.merge(batch.getProductId(), new SaleStock(((Number) row[1]).longValue(), batch),
					(a, b) -> new SaleStock(a.available() + b.available(),
							FefoAllocator.ORDER.compare(a.next(), b.next()) <= 0 ? a.next() : b.next()));
		}
		return stock;
	}

	/**
	 * Reserves {@code quantity} of a product for an online order from FEFO batches (D7). Idempotent per
	 * order and product. Throws INSUFFICIENT_STOCK when there is not enough sellable stock.
	 */
	@Transactional
	public List<StockReservation> reserve(Long productId, int quantity, Long orderId, Instant expiresAt) {
		ErpContext c = ctx();
		List<StockReservation> existing = reservations.findByBusinessIdAndOrderIdAndProductIdAndStatusNot(
				c.businessId(), orderId, productId, ReservationStatus.RELEASED);
		if (!existing.isEmpty()) {
			return existing;
		}
		if (quantity <= 0) {
			throw ErpException.invalid("Quantity must be more than 0");
		}
		List<InventoryBalance> locked = balances.lockProduct(c.businessId(), c.branchId(), productId);
		Map<Long, InventoryBatch> byId = batches
				.findByBusinessIdAndIdIn(c.businessId(), locked.stream().map(InventoryBalance::getBatchId).toList())
				.stream().collect(Collectors.toMap(InventoryBatch::getId, Function.identity()));
		List<FefoAllocator.Candidate> candidates = locked.stream()
				.map(b -> new FefoAllocator.Candidate(byId.get(b.getBatchId()), b)).toList();
		List<FefoAllocator.Pick> picks = FefoAllocator.allocate(candidates, quantity, LocalDate.now());
		if (picks.isEmpty()) {
			throw ErpException.conflict("INSUFFICIENT_STOCK", "Not enough sellable stock");
		}
		List<StockReservation> made = new ArrayList<>();
		for (FefoAllocator.Pick p : picks) {
			StockReservation r = new StockReservation();
			r.setBusinessId(c.businessId());
			r.setBranchId(c.branchId());
			r.setOrderId(orderId);
			r.setProductId(productId);
			r.setBatchId(p.batch().getId());
			r.setQuantity(p.quantity());
			r.setExpiresAt(expiresAt);
			r = reservations.save(r);
			apply(c, p.batch(), p.balance(), MovementType.RESERVE, 0, p.quantity(), 0, "ORDER", orderId,
					"reserve:" + r.getId(), null);
			made.add(r);
		}
		refreshProjection(c.businessId(), c.branchId(), productId);
		return made;
	}

	/** Gives a reservation back; a second release of the same reservation does nothing. */
	@Transactional
	public void release(StockReservation given, String reason) {
		ErpContext c = ctx();
		StockReservation r = lockReservation(c, given);
		if (r.getStatus() != ReservationStatus.ACTIVE) {
			return;
		}
		InventoryBatch batch = branchBatchAny(c, r.getBatchId());
		InventoryBalance balance = balances.lockByBatchIds(c.businessId(), List.of(r.getBatchId())).get(0);
		apply(c, batch, balance, MovementType.RELEASE, 0, -r.getQuantity(), 0, "ORDER", r.getOrderId(),
				"release:" + r.getId(), reason);
		r.close(ReservationStatus.RELEASED);
		refreshProjection(c.businessId(), batch.getBranchId(), batch.getProductId());
	}

	/** Turns a reservation into a sale at fulfilment: on hand and reserved both go down (baseline 6.3). */
	@Transactional
	public InventoryMovement consume(StockReservation given) {
		ErpContext c = ctx();
		StockReservation r = lockReservation(c, given);
		if (r.getStatus() == ReservationStatus.CONSUMED) {
			return movements.findByBusinessIdAndIdempotencyKey(c.businessId(), "consume:" + r.getId()).orElse(null);
		}
		if (r.getStatus() != ReservationStatus.ACTIVE) {
			throw ErpException.conflict("RESERVATION_CLOSED", "The reservation was released");
		}
		InventoryBatch batch = branchBatchAny(c, r.getBatchId());
		InventoryBalance balance = balances.lockByBatchIds(c.businessId(), List.of(r.getBatchId())).get(0);
		InventoryMovement m = apply(c, batch, balance, MovementType.SALE, -r.getQuantity(), -r.getQuantity(), 0,
				"ORDER", r.getOrderId(), "consume:" + r.getId(), null);
		r.close(ReservationStatus.CONSUMED);
		refreshProjection(c.businessId(), batch.getBranchId(), batch.getProductId());
		return m;
	}

	/** Reads the reservation again under a row lock: the caller's copy may be stale or detached. */
	private StockReservation lockReservation(ErpContext c, StockReservation given) {
		return reservations.lock(c.businessId(), given.getId())
				.orElseThrow(() -> ErpException.notFound("Reservation"));
	}

	@Transactional(readOnly = true)
	public long available(Integer businessId, Integer branchId, Long productId) {
		return balances.sellableAvailable(businessId, branchId, productId, LocalDate.now());
	}

	/** Rewrites the product's v1 stock quantity to the whole online units that can be sold now (ADR 0029, 0051). */
	@Transactional
	public void refreshProjection(Integer businessId, Integer branchId, Long productId) {
		long available = balances.sellableAvailable(businessId, branchId, productId, LocalDate.now());
		catalog.writeV1Quantity(businessId, branchId, productId, available);
	}

	/** A batch of a product in the context's branch, by its number. */
	@Transactional(readOnly = true)
	public Optional<InventoryBatch> findBatch(Long productId, String batchNo) {
		ErpContext c = ctx();
		return batches.findByBusinessIdAndBranchIdAndProductIdAndBatchNo(c.businessId(), c.branchId(), productId, batchNo);
	}

	@Transactional(readOnly = true)
	public InventoryBatch requireBatch(Integer businessId, Long batchId) {
		return batches.findByBusinessIdAndId(businessId, batchId).orElseThrow(() -> ErpException.notFound("Batch"));
	}

	/** Changes a batch's status (quarantine, recall, back to active); expired batches stay unsellable anyway. */
	@Transactional
	public InventoryBatch setStatus(Long batchId, BatchStatus status) {
		ErpContext c = ctx();
		InventoryBatch b = branchBatch(c, batchId);
		InventoryBalance balance = balances.lockByBatchIds(c.businessId(), List.of(batchId)).get(0);
		if (status != BatchStatus.ACTIVE && balance.getReserved() > 0) {
			throw ErpException.conflict("RESERVED", "Release the batch's reservations before blocking it");
		}
		b.setStatus(status);
		refreshProjection(c.businessId(), b.getBranchId(), b.getProductId());
		return b;
	}

	/** The movement already made under this key, if any. */
	@Transactional(readOnly = true)
	public Optional<InventoryMovement> made(String idempotencyKey) {
		return replay(ctx(), idempotencyKey);
	}

	private Optional<InventoryMovement> replay(ErpContext c, String key) {
		return key == null ? Optional.empty() : movements.findByBusinessIdAndIdempotencyKey(c.businessId(), key);
	}

	private InventoryBatch batch(ErpContext c, BatchSpec spec) {
		String batchNo = spec.batchNo() == null ? "" : spec.batchNo().trim().toUpperCase();
		if (batchNo.isEmpty() || batchNo.length() > 40) {
			throw ErpException.invalid("Batch number is required (up to 40 characters)");
		}
		Optional<InventoryBatch> found = batches.findByBusinessIdAndBranchIdAndProductIdAndBatchNo(c.businessId(),
				c.branchId(), spec.productId(), batchNo);
		if (found.isPresent()) {
			InventoryBatch b = found.get();
			if (spec.expiryDate() != null && b.getExpiryDate() != null && !spec.expiryDate().equals(b.getExpiryDate())) {
				throw ErpException.conflict("BATCH_MISMATCH",
						"Batch " + batchNo + " already exists with another expiry date");
			}
			return b;
		}
		BigDecimal mrp = nz(spec.mrp());
		BigDecimal selling = spec.sellingPrice() == null ? mrp : spec.sellingPrice();
		if (mrp.signum() > 0 && selling.compareTo(mrp) > 0) {
			throw ErpException.invalid("Selling price cannot be above MRP");
		}
		if (nz(spec.purchaseCost()).signum() < 0 || selling.signum() < 0) {
			throw ErpException.invalid("Prices cannot be negative");
		}
		if (spec.mfgDate() != null && spec.expiryDate() != null && !spec.expiryDate().isAfter(spec.mfgDate())) {
			throw ErpException.invalid("Expiry must be after the manufacturing date");
		}
		InventoryBatch b = new InventoryBatch();
		b.setBusinessId(c.businessId());
		b.setBranchId(c.branchId());
		b.setProductId(spec.productId());
		b.setBatchNo(batchNo);
		b.setMfgDate(spec.mfgDate());
		b.setExpiryDate(spec.expiryDate());
		b.setPurchaseCost(nz(spec.purchaseCost()));
		b.setSellingPrice(selling);
		b.setMrp(mrp);
		b = batches.save(b);
		InventoryBalance balance = new InventoryBalance();
		balance.setBusinessId(c.businessId());
		balance.setBranchId(c.branchId());
		balance.setBatchId(b.getId());
		balance.setProductId(spec.productId());
		balances.save(balance);
		balances.flush();
		return b;
	}

	private InventoryBatch branchBatch(ErpContext c, Long batchId) {
		InventoryBatch b = batches.findByBusinessIdAndId(c.businessId(), batchId)
				.orElseThrow(() -> ErpException.notFound("Batch"));
		if (!b.getBranchId().equals(c.branchId())) {
			throw ErpException.notFound("Batch");
		}
		return b;
	}

	/** A batch of the business in any branch the context may act in (system contexts: any branch). */
	private InventoryBatch branchBatchAny(ErpContext c, Long batchId) {
		InventoryBatch b = batches.findByBusinessIdAndId(c.businessId(), batchId)
				.orElseThrow(() -> ErpException.notFound("Batch"));
		if (!c.system() && !c.canActIn(b.getBranchId())) {
			throw ErpException.notFound("Batch");
		}
		return b;
	}

	private InventoryMovement apply(ErpContext c, InventoryBatch batch, InventoryBalance balance, MovementType type,
			int onHandDelta, int reservedDelta, int quarantinedDelta, String referenceType, Long referenceId,
			String idempotencyKey, String reason) {
		return apply(c, batch, balance, type, onHandDelta, reservedDelta, quarantinedDelta, referenceType, referenceId,
				idempotencyKey, reason, nz(batch.getPurchaseCost()), nz(batch.getPurchaseCost()));
	}

	/**
	 * The batch's carried stock value: units held (on hand and quarantined) times its unit cost, in paise.
	 * Every movement moves the stock account by the change in this, so rounding never builds up (phase 12).
	 */
	public static BigDecimal carriedValue(int units, BigDecimal unitCost) {
		return nz(unitCost).multiply(BigDecimal.valueOf(units)).setScale(2, java.math.RoundingMode.HALF_UP);
	}

	private InventoryMovement apply(ErpContext c, InventoryBatch batch, InventoryBalance balance, MovementType type,
			int onHandDelta, int reservedDelta, int quarantinedDelta, String referenceType, Long referenceId,
			String idempotencyKey, String reason, BigDecimal costBefore, BigDecimal unitCost) {
		int heldBefore = balance.getOnHand() + balance.getQuarantined();
		try {
			balance.apply(onHandDelta, reservedDelta, quarantinedDelta);
		} catch (IllegalStateException e) {
			throw ErpException.conflict("INSUFFICIENT_STOCK",
					"Not enough stock in batch " + batch.getBatchNo() + " for this change");
		}
		InventoryMovement m = new InventoryMovement();
		m.setBusinessId(c.businessId());
		m.setBranchId(batch.getBranchId());
		m.setBatchId(batch.getId());
		m.setProductId(batch.getProductId());
		m.setType(type);
		m.setChanges(onHandDelta, reservedDelta, quarantinedDelta);
		m.setAfter(balance);
		m.setReferenceType(referenceType);
		m.setReferenceId(referenceId);
		m.setIdempotencyKey(idempotencyKey);
		m.setReason(reason == null ? null : (reason.length() > 300 ? reason.substring(0, 300) : reason));
		m.setActorUserId(c.userId());
		int units = onHandDelta + quarantinedDelta;
		BigDecimal valueChange = carriedValue(heldBefore + units, unitCost).subtract(carriedValue(heldBefore, costBefore));
		m.setValueChange(valueChange);
		m = movements.save(m);
		if (units != 0 || valueChange.signum() != 0) {
			publish(new StockValueEvent(c.businessId(), batch.getBranchId(), m.getId(), batch.getId(),
					batch.getProductId(), type, units, unitCost, null, referenceType, referenceId, valueChange));
		}
		return m;
	}

	/**
	 * Corrects the cost of a batch whose details were incomplete (an opening batch); the stock value of
	 * the units held moves with it. A batch with a known cost keeps it: costs come from purchases.
	 */
	@Transactional
	public void correctCost(InventoryBatch batch, BigDecimal newCost) {
		ErpContext c = ctx();
		BigDecimal old = nz(batch.getPurchaseCost());
		if (old.compareTo(newCost) == 0) {
			return;
		}
		if (!batch.isDetailsIncomplete()) {
			throw ErpException.conflict("COST_FIXED", "The cost of batch " + batch.getBatchNo()
					+ " comes from its purchase; correct it with a purchase return or debit note");
		}
		InventoryBalance balance = balances.lockByBatchIds(c.businessId(), List.of(batch.getId())).get(0);
		int units = balance.getOnHand() + balance.getQuarantined();
		batch.setPurchaseCost(newCost);
		if (units != 0) {
			publish(new StockValueEvent(c.businessId(), batch.getBranchId(), null, batch.getId(),
					batch.getProductId(), MovementType.OPENING, units, newCost, newCost.subtract(old), "COST_CORRECTION",
					batch.getId(), carriedValue(units, newCost).subtract(carriedValue(units, old))));
		}
	}

	private void publish(StockValueEvent e) {
		valueListeners.orderedStream().forEach(l -> l.onStockValue(e));
	}

	private static BigDecimal nz(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
