package com.lylac.erp.inventory.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.domain.GstStates;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.domain.ReservationStatus;
import com.lylac.erp.inventory.domain.StockReservation;
import com.lylac.erp.inventory.infrastructure.StockReservationRepository;
import com.lylac.erp.organisation.application.GstRegistrationService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.order.inventory.ErpInventoryHook;
import com.salesmanager.core.business.services.shipping.delivery.DeliveryUnavailableException;
import com.salesmanager.core.business.services.storefront.offer.OfferMath;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.common.Delivery;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.zone.Zone;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderTotal;
import com.salesmanager.core.model.order.OrderTotalType;
import com.salesmanager.core.model.order.attributes.OrderAttribute;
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
	private final GstRegistrationService registrations;
	private final InventoryService inventory;
	private final CatalogService catalog;
	private final StockReservationRepository reservations;
	private final ApplicationEventPublisher events;
	private final StockCountService stockCounts;

	private final ObjectProvider<OrderFulfilmentListener> fulfilment;
	/** Each order line's offer discount (storefront plan R3), for the invoice. */
	private final ObjectProvider<StoreOfferService> offers;

	public ErpOrderInventoryHook(OrganisationService organisation, InventoryService inventory, CatalogService catalog,
			StockReservationRepository reservations, ApplicationEventPublisher events, StockCountService stockCounts,
			ObjectProvider<OrderFulfilmentListener> fulfilment, ObjectProvider<StoreOfferService> offers,
			GstRegistrationService registrations) {
		this.registrations = registrations;
		this.offers = offers;
		this.stockCounts = stockCounts;
		this.fulfilment = fulfilment;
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
		checkPlaceOfSupply(order, b);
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
					OrderFulfilmentListener.Fulfilment f = fulfilmentOf(order, b, consumed);
					fulfilment.orderedStream().forEach(l -> l.onFulfilled(f));
					// notification only: Shopizer delivers application events on another thread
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
					fulfilment.orderedStream().forEach(l -> l.onCancelledAfterFulfilment(b.getBusinessId(), b.getStoreId(),
							order.getId()));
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
			// the count is in online units; loose base units beyond the last whole pack are left alone
			int factor = catalog.product(b.getBusinessId(), product.getId()).onlineFactor();
			long now = inventory.available(b.getBusinessId(), b.getStoreId(), product.getId());
			if (now / factor == availableQuantity) {
				return null;
			}
			stockCounts.setAvailable(product.getId(), Math.multiplyExact(availableQuantity, factor), "Stock import counted at " + countedAt);
			return null;
		});
	}

	/**
	 * What the sales module needs to invoice the dispatched order: batches consumed, the price per
	 * unit and, with an offer, each product's discount shared across its batches by quantity, to
	 * the paisa (storefront plan §9.2).
	 */
	private OrderFulfilmentListener.Fulfilment fulfilmentOf(Order order, Branch b, List<StockReservation> consumed) {
		Map<Long, java.math.BigDecimal> price = new LinkedHashMap<>();
		Map<Long, java.math.BigDecimal> discount = new LinkedHashMap<>();
		Map<Long, Integer> ordered = new LinkedHashMap<>();
		StoreOfferService offerService = offers.getIfAvailable();
		Map<Long, java.math.BigDecimal> byLine = offerService == null ? Map.of()
				: offerService.lineDiscounts(order.getOrderProducts().stream().map(OrderProduct::getId).toList());
		for (OrderProduct op : order.getOrderProducts()) {
			catalog.bySku(b.getBusinessId(), b.getStoreId(), op.getSku()).ifPresent(p -> {
				price.putIfAbsent(p.productId(), op.getOneTimeCharge());
				ordered.merge(p.productId(), op.getProductQuantity(), Integer::sum);
				java.math.BigDecimal d = byLine.get(op.getId());
				if (d != null) {
					discount.merge(p.productId(), d, java.math.BigDecimal::add);
				}
			});
		}
		// the order's price is for one online unit; what was reserved for it says how many base units that
		// was when the order was placed, whatever the packs are now (ADR 0051)
		price.replaceAll((productId, amount) -> {
			int base = consumed.stream().filter(r -> productId.equals(r.getProductId()))
					.mapToInt(StockReservation::getQuantity).sum();
			int factor = base / ordered.get(productId);
			return amount == null || factor <= 1 ? amount : ProductInfo.perBaseUnit(amount, factor);
		});
		// the base units reserved for one unit ordered, when they divide evenly; else the lines are billed loose
		Map<Long, Integer> perItem = new LinkedHashMap<>();
		ordered.forEach((productId, count) -> {
			int base = consumed.stream().filter(r -> productId.equals(r.getProductId()))
					.mapToInt(StockReservation::getQuantity).sum();
			perItem.put(productId, count > 0 && base % count == 0 ? base / count : 1);
		});
		Map<Long, java.math.BigDecimal> shareOf = new LinkedHashMap<>();
		discount.forEach((productId, amount) -> {
			List<StockReservation> mine = consumed.stream().filter(r -> productId.equals(r.getProductId())).toList();
			List<java.math.BigDecimal> shares = OfferMath.share(
					mine.stream().map(r -> java.math.BigDecimal.valueOf(r.getQuantity())).toList(), amount);
			for (int i = 0; i < mine.size(); i++) {
				shareOf.put(mine.get(i).getId(), shares.get(i));
			}
		});
		List<OrderFulfilmentListener.Line> lines = consumed.stream().map(r -> new OrderFulfilmentListener.Line(
				r.getProductId(), r.getBatchId(), r.getQuantity(),
				price.getOrDefault(r.getProductId(), java.math.BigDecimal.ZERO),
				shareOf.getOrDefault(r.getId(), java.math.BigDecimal.ZERO),
				perItem.getOrDefault(r.getProductId(), 1))).toList();
		String name = order.getBilling() == null ? null
				: ((order.getBilling().getFirstName() == null ? "" : order.getBilling().getFirstName()) + " "
						+ (order.getBilling().getLastName() == null ? "" : order.getBilling().getLastName())).trim();
		String phone = order.getBilling() == null ? null : order.getBilling().getTelephone();
		String method = methodOf(order);
		return new OrderFulfilmentListener.Fulfilment(b.getBusinessId(), b.getStoreId(), order.getId(),
				order.getCustomerId(), name, order.getCustomerEmailAddress(), phone, lines, method,
				DELIVERY.equals(method) ? deliveryState(order) : null, deliveryCharge(order), order.getTotal());
	}

	/** What the order charged for delivery: its shipping and handling totals (GST fix plan S4). */
	static java.math.BigDecimal deliveryCharge(Order order) {
		java.math.BigDecimal sum = java.math.BigDecimal.ZERO;
		if (order.getOrderTotal() != null) {
			for (OrderTotal t : order.getOrderTotal()) {
				if ((t.getOrderTotalType() == OrderTotalType.SHIPPING || t.getOrderTotalType() == OrderTotalType.HANDLING)
						&& t.getValue() != null) {
					sum = sum.add(t.getValue());
				}
			}
		}
		return sum.setScale(2, java.math.RoundingMode.HALF_UP);
	}

	/** The order attribute the checkout writes: DELIVERY or PICKUP (ADR 0020). */
	static final String METHOD_ATTRIBUTE = "deliveryMethod";
	static final String DELIVERY = "DELIVERY";
	static final String PICKUP = "PICKUP";

	/**
	 * GST fix plan phase 1 (S1, S6): a GST-registered pharmacy bills a delivery by the state it goes to, so
	 * the address must name a state the GST list knows; a composition pharmacy may not supply to another
	 * state at all. A pickup is supplied in the branch's own state. An unregistered pharmacy charges no GST
	 * and is not checked.
	 */
	void checkPlaceOfSupply(Order order, Branch b) throws ServiceException {
		BusinessSettings s = organisation.settings(b.getBusinessId()).orElse(null);
		if (s == null || s.getGstScheme() == GstScheme.UNREGISTERED) {
			return;
		}
		if (b.getRegistrationId() == null && registrations.registeredOn(b.getBusinessId(), LocalDate.now())) {
			// ADR 0054: a branch cannot issue a GST invoice until it has a registration for its state
			throw new DeliveryUnavailableException("This branch of the pharmacy cannot bill online orders yet. "
					+ "Choose another branch or try again later.");
		}
		if (!DELIVERY.equals(methodOf(order))) {
			return;
		}
		String state = deliveryState(order);
		if (state == null) {
			throw new DeliveryUnavailableException(
					"Choose the state of your delivery address, so the pharmacy can bill the order correctly.");
		}
		String own = organisation.branchState(b.getBusinessId(), b.getStoreId());
		if (s.getGstScheme() == GstScheme.COMPOSITION && own != null && !own.equals(state)) {
			throw new DeliveryUnavailableException("This pharmacy can deliver only within " + GstStates.nameOf(own)
					+ ". Choose an address in " + GstStates.nameOf(own) + " or collect the order from the pharmacy.");
		}
	}

	/** DELIVERY or PICKUP as the checkout chose it; an order with no such choice is a delivery. */
	static String methodOf(Order order) {
		if (order.getOrderAttributes() != null) {
			for (OrderAttribute a : order.getOrderAttributes()) {
				if (METHOD_ATTRIBUTE.equals(a.getKey()) && a.getValue() != null) {
					return PICKUP.equalsIgnoreCase(a.getValue().trim()) ? PICKUP : DELIVERY;
				}
			}
		}
		return "storePickUp".equals(order.getShippingModuleCode()) ? PICKUP : DELIVERY;
	}

	/**
	 * The GST state code of the address the order goes to, or null when unknown: the delivery address,
	 * else the billing address, as the order pages show it (its zone, else the state typed).
	 */
	static String deliveryState(Order order) {
		Delivery d = order.getDelivery();
		if (d != null && (d.getZone() != null || (d.getState() != null && !d.getState().isBlank()))) {
			return stateOf(d.getCountry(), d.getZone(), d.getState());
		}
		Billing b = order.getBilling();
		return b == null ? null : stateOf(b.getCountry(), b.getZone(), b.getState());
	}

	private static String stateOf(Country country, Zone zone, String typed) {
		if (country != null && country.getIsoCode() != null && !"IN".equalsIgnoreCase(country.getIsoCode())) {
			return null;
		}
		if (zone != null && zone.getCode() != null) {
			Optional<String> code = GstStates.codeOf(zone.getCode());
			if (code.isPresent()) {
				return code.get();
			}
		}
		return GstStates.codeOf(typed).orElse(null);
	}

	/** Ordered quantity per product id, in base units (ADR 0051); a SKU the branch does not sell fails the order. */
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
			lines.merge(p.productId(), Math.multiplyExact(op.getProductQuantity(), p.onlineFactor()), Math::addExact);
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
