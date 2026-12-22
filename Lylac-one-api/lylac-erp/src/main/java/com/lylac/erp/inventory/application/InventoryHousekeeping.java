package com.lylac.erp.inventory.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.inventory.domain.StockReservation;
import com.lylac.erp.inventory.infrastructure.InventoryBatchRepository;
import com.lylac.erp.inventory.infrastructure.StockReservationRepository;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * Scheduled inventory work:
 * <ul>
 * <li>an unconfirmed online order whose reservation passed its deadline (D7, default 24 hours) is
 * cancelled, which releases its stock (baseline 6.4); one order per transaction;</li>
 * <li>once a day, products with a batch that expired overnight get their v1 stock projection
 * refreshed, so the storefront stops offering expired stock.</li>
 * </ul>
 */
@Component
public class InventoryHousekeeping {

	private static final Logger LOG = LoggerFactory.getLogger(InventoryHousekeeping.class);

	private final StockReservationRepository reservations;
	private final InventoryBatchRepository batches;
	private final InventoryService inventory;
	private final OrganisationService organisation;
	private final OrderService orders;
	private final MerchantStoreService stores;
	private final TransactionTemplate tx;
	private final boolean enabled;

	public InventoryHousekeeping(StockReservationRepository reservations, InventoryBatchRepository batches,
			InventoryService inventory, OrganisationService organisation, OrderService orders,
			MerchantStoreService stores, PlatformTransactionManager transactionManager,
			@Value("${lylac.erp.jobs.enabled:true}") boolean enabled) {
		this.reservations = reservations;
		this.batches = batches;
		this.inventory = inventory;
		this.organisation = organisation;
		this.orders = orders;
		this.stores = stores;
		this.tx = new TransactionTemplate(transactionManager);
		this.enabled = enabled;
	}

	@Scheduled(fixedDelayString = "${lylac.erp.reservations.delay-ms:300000}", initialDelay = 60000)
	public void scheduledExpiry() {
		if (enabled) {
			expireReservations(Instant.now());
		}
	}

	@Scheduled(cron = "${lylac.erp.expiry.cron:0 15 0 * * *}")
	public void scheduledExpiredBatches() {
		if (enabled) {
			refreshExpired(LocalDate.now());
		}
	}

	/** Cancels unconfirmed orders whose reservations expired before {@code now}; returns how many. */
	public int expireReservations(Instant now) {
		List<StockReservation> due = tx.execute(s -> reservations.expired(now, PageRequest.of(0, 500)));
		Map<Long, StockReservation> byOrder = new LinkedHashMap<>();
		due.forEach(r -> byOrder.putIfAbsent(r.getOrderId(), r));
		int cancelled = 0;
		for (StockReservation r : byOrder.values()) {
			try {
				tx.executeWithoutResult(s -> ErpContextHolder.runAs(ErpContext.system(r.getBusinessId(), r.getBranchId()),
						() -> expire(r)));
				cancelled++;
			} catch (RuntimeException e) {
				LOG.warn("Reservation of order {} could not be expired: {}", r.getOrderId(), e.getMessage());
			}
		}
		return cancelled;
	}

	private void expire(StockReservation r) {
		try {
			Order order = orders.getById(r.getOrderId());
			MerchantStore store = stores.getById(r.getBranchId());
			if (order != null && order.getStatus() == OrderStatus.ORDERED) {
				orders.changeStatus(order, OrderStatus.CANCELED,
						"Not confirmed by the pharmacy in time; the reserved stock was released", store);
				return;
			}
		} catch (Exception e) {
			throw new IllegalStateException(e.getMessage(), e);
		}
		// not cancellable any more: release only what is still held
		reservations.findByBusinessIdAndOrderIdAndStatusOrderByIdAsc(r.getBusinessId(), r.getOrderId(),
				com.lylac.erp.inventory.domain.ReservationStatus.ACTIVE).forEach(x -> {
					if (x.getExpiresAt() != null) {
						inventory.release(x, "Reservation expired");
					}
				});
	}

	/** Refreshes the v1 projection of products whose batches expired before {@code day}. */
	public int refreshExpired(LocalDate day) {
		int refreshed = 0;
		List<Integer> businesses = tx.execute(s -> organisation.activatedBusinesses());
		for (Integer business : businesses) {
			for (Branch b : tx.execute(s -> organisation.branches(business))) {
				List<Long> products = tx.execute(s -> batches.productsWithExpiredBatches(business, b.getStoreId(), day));
				for (Long product : products) {
					tx.executeWithoutResult(s -> ErpContextHolder.runAs(ErpContext.system(business, b.getStoreId()),
							() -> inventory.refreshProjection(business, b.getStoreId(), product)));
					refreshed++;
				}
			}
		}
		return refreshed;
	}
}
