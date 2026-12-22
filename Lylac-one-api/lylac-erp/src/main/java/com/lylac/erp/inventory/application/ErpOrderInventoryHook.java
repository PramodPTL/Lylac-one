package com.lylac.erp.inventory.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.domain.ReservationStatus;
import com.lylac.erp.inventory.domain.StockReservation;
import com.lylac.erp.inventory.infrastructure.StockReservationRepository;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.order.inventory.ErpInventoryHook;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * Online orders on ERP inventory (baseline section 6, plan V2.8, ADR 0029):
 * <ul>
 * <li>placement reserves FEFO batches for the branch whose page the customer used (D27);</li>
 * <li>PROCESSED (the pharmacy confirms) keeps the reservation and removes its deadline;</li>
 * <li>OUT_FOR_DELIVERY or READY_FOR_PICKUP consumes it: stock leaves the shelf;</li>
 * <li>CANCELED releases what is still reserved; stock that already left comes back into quarantine.</li>
 * </ul>
 * Runs in the order's transaction under a system context for the branch, so v1 code paths with no
 * admin user work.
 */
@Component
public class ErpOrderInventoryHook implements ErpInventoryHook {

	private final OrganisationService organisation;
	private final InventoryService inventory;
	private final CatalogService catalog;
	private final StockReservationRepository reservations;
	private final ApplicationEventPublisher events;
	private final StockCountService stockCounts;

	public ErpOrderInventoryHook(OrganisationService organisation, InventoryService inventory, CatalogService catalog,
			StockReservationRepository reservations, ApplicationEventPublisher events, StockCountService stockCounts) {
		this.stockCounts = stockCounts;
		this.organisation = organisation;
		this.inventory = inventory;
		this.catalog = catalog;
		this.reservations = reservations;
		this.events = events;
	}

	@Override
	public boolean manages(MerchantStore store) {
		return branch(store).map(b -> organisation.settings(b.getBusinessId())
				.map(s -> s.isErpInventoryActive()).orElse(false)).orElse(false);
	}

	@Override
	public void checkAvailable(Order order, MerchantStore store) throws ServiceException {
		Branch b = requireBranch(store);
		run(b, () -> {
			for (Map.Entry<Long, Integer> line : lines(order, b).entrySet()) {
				if (inventory.available(b.getBusinessId(), b.getStoreId(), line.getKey()) < line.getValue()) {
					throw ErpException.conflict("INSUFFICIENT_STOCK", "Not enough stock");
				}
			}
			return null;
		});
	}

	@Override
	public void reserve(Order order, MerchantStore store) throws ServiceException {
		Branch b = requireBranch(store);
		Instant expires = Instant.now().plus(b.getReservationTimeoutHours(), ChronoUnit.HOURS);
		run(b, () -> {
			for (Map.Entry<Long, Integer> line : lines(order, b).entrySet()) {
				inventory.reserve(line.getKey(), line.getValue(), order.getId(), expires);
			}
			return null;
		});
	}

	@Override
	public void onStatusChange(Order order, OrderStatus from, OrderStatus to, MerchantStore store)
			throws ServiceException {
		Branch b = requireBranch(store);
		run(b, () -> {
			List<StockReservation> active = reservations.findByBusinessIdAndOrderIdAndStatusOrderByIdAsc(
					b.getBusinessId(), order.getId(), ReservationStatus.ACTIVE);
			switch (to) {
			case PROCESSED -> active.forEach(r -> r.setExpiresAt(null));
			case OUT_FOR_DELIVERY, READY_FOR_PICKUP -> {
				List<StockReservation> consumed = new ArrayList<>();
				for (StockReservation r : active) {
					inventory.consume(r);
					consumed.add(r);
				}
				if (!consumed.isEmpty()) {
					events.publishEvent(new OrderFulfilledEvent(b.getBusinessId(), b.getStoreId(), order.getId(), consumed));
				}
			}
			case CANCELED -> {
				active.forEach(r -> inventory.release(r, "Order cancelled"));
				List<StockReservation> left = reservations.findByBusinessIdAndOrderIdAndStatusOrderByIdAsc(
						b.getBusinessId(), order.getId(), ReservationStatus.CONSUMED);
				for (StockReservation r : left) {
					// stock that left the shelf comes back to quarantine, never straight to sale (13.5)
					inventory.change(r.getBatchId(), MovementType.CUSTOMER_RETURN, 0, r.getQuantity(), "ORDER",
							order.getId(), "order-return:" + r.getId(), "Order cancelled after dispatch");
				}
				if (!left.isEmpty()) {
					events.publishEvent(new OrderCancelledAfterFulfilmentEvent(b.getBusinessId(), b.getStoreId(),
							order.getId()));
				}
			}
			default -> {
				// DELIVERED, REFUNDED and going back from dispatch to processing change no stock
			}
			}
			return null;
		});
	}

	@Override
	public void applyCount(MerchantStore store, Product product, int availableQuantity, Date countedAt)
			throws ServiceException {
		Branch b = requireBranch(store);
		run(b, () -> {
			stockCounts.setAvailable(product.getId(), availableQuantity, "Stock import counted at " + countedAt);
			return null;
		});
	}

	/** Ordered quantity per product id; a SKU the branch does not sell fails the order. */
	private Map<Long, Integer> lines(Order order, Branch b) {
		Map<Long, Integer> lines = new LinkedHashMap<>();
		if (order.getOrderProducts() == null) {
			return lines;
		}
		for (OrderProduct op : order.getOrderProducts()) {
			if (op.getProductQuantity() <= 0) {
				throw ErpException.invalid("Invalid quantity for " + op.getSku());
			}
			ProductInfo p = catalog.bySku(b.getBusinessId(), b.getStoreId(), op.getSku())
					.orElseThrow(() -> ErpException.conflict("INSUFFICIENT_STOCK",
							"Product " + op.getSku() + " is not sold by this store"));
			lines.merge(p.productId(), op.getProductQuantity(), Integer::sum);
		}
		return lines;
	}

	private Optional<Branch> branch(MerchantStore store) {
		if (store == null || store.getId() == null) {
			return Optional.empty();
		}
		Integer business = OrganisationService.businessOf(store).getId();
		return organisation.branches(business).stream().filter(x -> x.getStoreId().equals(store.getId())).findFirst();
	}

	private Branch requireBranch(MerchantStore store) throws ServiceException {
		return branch(store).orElseThrow(() -> new ServiceException(ServiceException.EXCEPTION_INVENTORY_MISMATCH,
				"The store is not an ERP branch"));
	}

	private interface Work {
		Object run();
	}

	/** Runs under a system context for the branch and turns ERP errors into the v1 service error. */
	private void run(Branch b, Work work) throws ServiceException {
		try {
			ErpContextHolder.callAs(ErpContext.system(b.getBusinessId(), b.getStoreId()), work::run);
		} catch (ErpException e) {
			throw new ServiceException(ServiceException.EXCEPTION_INVENTORY_MISMATCH, e.getMessage());
		}
	}
}
