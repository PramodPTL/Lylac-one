package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.application.ProductUnits;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.web.ErpPaging;
import com.lylac.erp.inventory.domain.BatchStatus;
import com.lylac.erp.inventory.domain.ExpiryAlert;
import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.infrastructure.ExpiringStockQuery;
import com.lylac.erp.inventory.infrastructure.ExpiryAlertRepository;
import com.lylac.erp.inventory.infrastructure.InventoryBalanceRepository;
import com.lylac.erp.inventory.infrastructure.InventoryBatchRepository;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;

/**
 * Expiry operations (plan V8.1, V8.2): the near-expiry and expired report, a daily scan that records
 * each branch's figures, and the write-off of expired stock, which the stock ledger posts to expired
 * and damaged stock at cost (ADR 0030).
 */
@Service
public class ExpiryService {

	private final com.lylac.erp.purchasing.application.ItcReversalService itc;

	private static final Logger LOG = LoggerFactory.getLogger(ExpiryService.class);

	public record ExpiryRow(Long batchId, Long productId, String productName, String batchNo, LocalDate expiryDate,
			long daysLeft, String state, String status, int onHand, int reserved, int quarantined, BigDecimal unitCost,
			BigDecimal value, String baseUnit, List<ProductUnits.Pack> packs) {
	}

	public record ExpiryReport(LocalDate asOf, int windowDays, List<ExpiryRow> rows, int nearBatches, BigDecimal nearValue,
			int expiredBatches, BigDecimal expiredValue) {
	}

	/** The expiry figures of the branch for the alert window, without the rows. */
	public record ExpirySummary(int windowDays, int nearBatches, BigDecimal nearValue, int expiredBatches,
			BigDecimal expiredValue) {
	}

	private final InventoryBatchRepository batches;
	private final InventoryBalanceRepository balances;
	private final ExpiryAlertRepository alerts;
	private final InventoryService inventory;
	private final CatalogService catalog;
	private final OrganisationService organisation;
	private final AuditService audit;
	private final ExpiringStockQuery expiring;
	private final TransactionTemplate tx;
	private final boolean enabled;

	public ExpiryService(InventoryBatchRepository batches, InventoryBalanceRepository balances, ExpiryAlertRepository alerts,
			InventoryService inventory, CatalogService catalog, OrganisationService organisation, AuditService audit,
			ExpiringStockQuery expiring, PlatformTransactionManager transactionManager, @Value("${lylac.erp.jobs.enabled:true}") boolean enabled,
			com.lylac.erp.purchasing.application.ItcReversalService itc) {
		this.itc = itc;
		this.batches = batches;
		this.balances = balances;
		this.alerts = alerts;
		this.inventory = inventory;
		this.catalog = catalog;
		this.organisation = organisation;
		this.audit = audit;
		this.expiring = expiring;
		this.tx = new TransactionTemplate(transactionManager);
		this.enabled = enabled;
	}

	/**
	 * Batches of the branch with stock that expire within {@code windowDays} (the business's alert window
	 * when not given) or have expired, soonest first, valued at cost.
	 */
	@Transactional(readOnly = true)
	public ExpiryReport report(Integer windowDays, LocalDate asOf) {
		ErpContext c = ErpContextHolder.current();
		return report(c.businessId(), c.branchId(), windowDays, asOf == null ? LocalDate.now() : asOf);
	}

	/**
	 * One page of the branch's stock that carries an expiry date, soonest first by default (ADR 0050).
	 *
	 * @param status {@code EXPIRED}, or {@code 30}, {@code 60} or {@code 90} for what expires in that many days
	 *               and has not expired yet; null for all. {@code from} and {@code to} narrow it further.
	 */
	@Transactional(readOnly = true)
	public Page<ExpiryRow> page(String text, String status, LocalDate from, LocalDate to, Long supplierId,
			ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		LocalDate today = LocalDate.now();
		LocalDate first = from, last = to;
		if (status != null && !status.isBlank()) {
			switch (status.trim().toUpperCase(java.util.Locale.ROOT)) {
			case "EXPIRED" -> last = earlier(last, today.minusDays(1));
			case "30", "60", "90" -> {
				first = first == null || first.isBefore(today) ? today : first;
				last = earlier(last, today.plusDays(Integer.parseInt(status.trim())));
			}
			default -> throw new ErpException(HttpStatus.BAD_REQUEST, "LIST_FILTER", "status must be one of EXPIRED, 30, 60, 90");
			}
		}
		ExpiringStockQuery.Filter filter = new ExpiringStockQuery.Filter(text, first, last, supplierId);
		Pageable page = ErpPaging.pageable(request, 25, null);
		String sort = ErpPaging.key(request, ExpiringStockQuery.sorts(), "expiry");
		List<ExpiringStockQuery.Row> found = expiring.page(c.businessId(), c.branchId(), filter, sort,
				ErpPaging.descending(request, false), page.getPageSize(), page.getOffset());
		Map<Long, ProductUnits> units = catalog.unitsOf(c.businessId(), found.stream().map(ExpiringStockQuery.Row::productId).toList());
		List<ExpiryRow> rows = found.stream().map(r -> row(r, today, units.getOrDefault(r.productId(), ProductUnits.NONE)))
				.toList();
		return new PageImpl<>(rows, page, expiring.count(c.businessId(), c.branchId(), filter));
	}

	private static ExpiryRow row(ExpiringStockQuery.Row r, LocalDate today, ProductUnits units) {
		long left = ChronoUnit.DAYS.between(today, r.expiryDate());
		String state = left < 0 ? "EXPIRED" : left <= 30 ? "NEAR" : left <= 90 ? "WATCH" : "OK";
		return new ExpiryRow(r.batchId(), r.productId(), r.productName(), r.batchNo(), r.expiryDate(), left, state, r.status(),
				r.onHand(), r.reserved(), r.quarantined(), r.unitCost(), r.value(), units.baseUnit(), units.packs());
	}

	private static LocalDate earlier(LocalDate a, LocalDate b) {
		return a == null || a.isAfter(b) ? b : a;
	}

	/** What has expired and what expires within the business's alert window, at cost: the report's totals without its rows. */
	@Transactional(readOnly = true)
	public ExpirySummary summary() {
		ErpContext c = ErpContextHolder.current();
		int window = organisation.requireSettings(c.businessId()).getExpiryAlertDays();
		LocalDate today = LocalDate.now();
		ExpiringStockQuery.Totals t = expiring.totals(c.businessId(), c.branchId(), today, today.plusDays(window));
		return new ExpirySummary(window, t.nearBatches(), t.nearValue(), t.expiredBatches(), t.expiredValue());
	}

	private ExpiryReport report(Integer businessId, Integer branchId, Integer windowDays, LocalDate day) {
		int window = windowDays != null ? windowDays : organisation.requireSettings(businessId).getExpiryAlertDays();
		if (window < 0 || window > 730) {
			throw ErpException.invalid("The window is 0 to 730 days");
		}
		List<InventoryBatch> due = batches.list(businessId, branchId, null, null, day.plusDays(window + 1L),
				PageRequest.of(0, 2000));
		Map<Long, InventoryBalance> held = balances
				.findByBusinessIdAndBatchIdIn(businessId, due.stream().map(InventoryBatch::getId).toList()).stream()
				.collect(Collectors.toMap(InventoryBalance::getBatchId, Function.identity()));
		Map<Long, String> names = new HashMap<>();
		Map<Long, ProductUnits> packsOf = catalog.unitsOf(businessId,
				due.stream().map(InventoryBatch::getProductId).toList());
		List<ExpiryRow> rows = new ArrayList<>();
		int nearBatches = 0, expiredBatches = 0;
		BigDecimal nearValue = BigDecimal.ZERO, expiredValue = BigDecimal.ZERO;
		for (InventoryBatch b : due) {
			InventoryBalance bal = held.get(b.getId());
			int units = bal == null ? 0 : bal.getOnHand() + bal.getQuarantined();
			if (units <= 0 || b.getExpiryDate() == null || b.getStatus() == BatchStatus.WRITTEN_OFF) {
				continue;
			}
			long left = ChronoUnit.DAYS.between(day, b.getExpiryDate());
			BigDecimal cost = b.getPurchaseCost() == null ? BigDecimal.ZERO : b.getPurchaseCost();
			BigDecimal value = cost.multiply(BigDecimal.valueOf(units)).setScale(2, RoundingMode.HALF_UP);
			boolean expired = !b.getExpiryDate().isAfter(day) && b.isExpiredOn(day);
			String state = expired ? "EXPIRED" : left <= 30 ? "NEAR" : "WATCH";
			String name = names.computeIfAbsent(b.getProductId(), id -> {
				ProductInfo p = catalog.product(businessId, id);
				return p.name();
			});
			rows.add(new ExpiryRow(b.getId(), b.getProductId(), name, b.getBatchNo(), b.getExpiryDate(), left, state,
					b.getStatus().name(), bal.getOnHand(), bal.getReserved(), bal.getQuarantined(), cost, value,
					packsOf.getOrDefault(b.getProductId(), ProductUnits.NONE).baseUnit(),
					packsOf.getOrDefault(b.getProductId(), ProductUnits.NONE).packs()));
			if (expired) {
				expiredBatches++;
				expiredValue = expiredValue.add(value);
			} else {
				nearBatches++;
				nearValue = nearValue.add(value);
			}
		}
		return new ExpiryReport(day, window, rows, nearBatches, nearValue, expiredBatches, expiredValue);
	}

	@Scheduled(cron = "${lylac.erp.expiry-scan.cron:0 20 0 * * *}")
	public void scheduledScan() {
		if (enabled) {
			scan(LocalDate.now());
		}
	}

	/** The daily scan (V8.1): records every active business's branches' figures for the day, once per day. */
	public int scan(LocalDate day) {
		int recorded = 0;
		for (Integer business : tx.execute(s -> organisation.activatedBusinesses())) {
			for (Branch b : tx.execute(s -> organisation.branches(business))) {
				try {
					Boolean made = tx.execute(s -> ErpContextHolder.callAs(ErpContext.system(business, b.getStoreId()),
							() -> record(business, b.getStoreId(), day)));
					recorded += Boolean.TRUE.equals(made) ? 1 : 0;
				} catch (RuntimeException e) {
					LOG.warn("Expiry scan of branch {} failed: {}", b.getStoreId(), e.getMessage());
				}
			}
		}
		return recorded;
	}

	private boolean record(Integer business, Integer branch, LocalDate day) {
		ExpiryReport r = report(business, branch, null, day);
		ExpiryAlert a = alerts.findByBusinessIdAndBranchIdAndScanDate(business, branch, day).orElse(null);
		boolean made = a == null;
		if (made) {
			a = new ExpiryAlert();
			a.setBusinessId(business);
			a.setBranchId(branch);
			a.setScanDate(day);
			a.setWindowDays(r.windowDays());
		}
		a.setNearBatches(r.nearBatches());
		a.setNearUnits(r.rows().stream().filter(x -> !"EXPIRED".equals(x.state())).mapToInt(x -> x.onHand() + x.quarantined()).sum());
		a.setNearValue(r.nearValue());
		a.setExpiredBatches(r.expiredBatches());
		a.setExpiredUnits(r.rows().stream().filter(x -> "EXPIRED".equals(x.state())).mapToInt(x -> x.onHand() + x.quarantined()).sum());
		a.setExpiredValue(r.expiredValue());
		alerts.save(a);
		return made;
	}

	@Transactional(readOnly = true)
	public List<ExpiryAlert> alerts() {
		ErpContext c = ErpContextHolder.current();
		return alerts.findByBusinessIdAndBranchIdOrderByScanDateDesc(c.businessId(), c.branchId(), PageRequest.of(0, 30));
	}

	/**
	 * Writes an expired batch off (V8.2): everything held, on hand and in quarantine, leaves stock with an
	 * expiry write-off movement, the stock ledger posts its cost to expired and damaged stock, and the
	 * batch is marked written off. Batches not yet expired go through a stock adjustment instead.
	 */
	@Transactional
	public InventoryBatch writeOff(Long batchId, String reason) {
		return writeOff(batchId, reason, null);
	}

	/**
	 * As above, and the input tax credit of the units goes back (GST fix plan E1): from the batch's purchase lines,
	 * or {@code openingItc} for opening stock, which is asked for rather than guessed.
	 */
	@Transactional
	public InventoryBatch writeOff(Long batchId, String reason,
			com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc openingItc) {
		ErpContext c = ErpContextHolder.current();
		InventoryBatch b = inventory.requireBatch(c.businessId(), batchId);
		if (!b.getBranchId().equals(c.branchId())) {
			throw ErpException.notFound("Batch");
		}
		if (!b.isExpiredOn(LocalDate.now())) {
			throw ErpException.conflict("NOT_EXPIRED", "Batch " + b.getBatchNo() + " has not expired; use a stock adjustment");
		}
		InventoryBalance bal = balances.lockByBatchIds(c.businessId(), List.of(batchId)).get(0);
		if (bal.getReserved() > 0) {
			throw ErpException.conflict("RESERVED", "Release the batch's reservations first");
		}
		if (bal.getOnHand() + bal.getQuarantined() <= 0) {
			throw ErpException.conflict("NOTHING_HELD", "Batch " + b.getBatchNo() + " holds no stock");
		}
		String why = reason == null || reason.isBlank() ? "Expired" : reason.trim();
		// counted before the change, which empties the balance
		int units = bal.getOnHand() + bal.getQuarantined();
		inventory.change(batchId, MovementType.EXPIRY_WRITE_OFF, -bal.getOnHand(), -bal.getQuarantined(), "EXPIRY_WRITE_OFF",
				batchId, "expiry-write-off:" + batchId, why);
		itc.reverse(c.businessId(), c.branchId(), batchId, units,
				com.lylac.erp.purchasing.application.ItcReversalService.EXPIRED, "EXPIRY_WRITE_OFF", batchId,
				"expiry-write-off:" + batchId, openingItc, LocalDate.now());
		InventoryBatch done = inventory.setStatus(batchId, BatchStatus.WRITTEN_OFF);
		audit.record("InventoryBatch", batchId, "EXPIRY_WRITE_OFF", null, Map.of("reason", why));
		return done;
	}
}
