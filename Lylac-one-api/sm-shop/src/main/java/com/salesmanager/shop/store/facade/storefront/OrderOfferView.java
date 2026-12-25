package com.salesmanager.shop.store.facade.storefront;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.salesmanager.core.business.repositories.storefront.offer.StoreOfferRepository;
import com.salesmanager.core.business.services.storefront.offer.StoreOfferService;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.storefront.offer.StoreOffer;
import com.salesmanager.core.model.storefront.offer.StoreOfferRedemption;
import com.salesmanager.shop.model.order.ReadableOrderProduct;
import com.salesmanager.shop.model.storefront.offer.ReadableOrderOffer;

/**
 * The offer an order used, for the customer's order page and the confirmation (storefront plan
 * §11.2): code, title, discount and each line's share. Shown whatever the offers switch says, since
 * it describes money already agreed.
 */
@Component
public class OrderOfferView {

	private final StoreOfferService offers;
	private final StoreOfferRepository offerRows;

	public OrderOfferView(StoreOfferService offers, StoreOfferRepository offerRows) {
		this.offers = offers;
		this.offerRows = offerRows;
	}

	/** The order's offer, or null when it used none. */
	public ReadableOrderOffer offer(Order order) {
		Optional<StoreOfferRedemption> r = offers.redemption(order == null ? null : order.getId());
		if (r.isEmpty()) {
			return null;
		}
		StoreOffer offer = offerRows.findById(r.get().getOfferId()).orElse(null);
		return new ReadableOrderOffer(offer == null ? null : offer.getCode(), offer == null ? null : offer.getTitle(),
				r.get().getAmount(), r.get().getStatus().name());
	}

	/** Each readable line's discount, matched by SKU to the order's own lines. */
	public void addLineDiscounts(Order order, List<ReadableOrderProduct> lines) {
		if (order == null || order.getOrderProducts() == null || lines == null || lines.isEmpty()) {
			return;
		}
		Map<Long, BigDecimal> byId = offers.lineDiscounts(order.getOrderProducts().stream().map(OrderProduct::getId).toList());
		if (byId.isEmpty()) {
			return;
		}
		Map<String, BigDecimal> bySku = new HashMap<>();
		for (OrderProduct op : order.getOrderProducts()) {
			BigDecimal d = byId.get(op.getId());
			if (d != null && op.getSku() != null) {
				bySku.merge(op.getSku(), d, BigDecimal::add);
			}
		}
		for (ReadableOrderProduct line : lines) {
			if (line.getSku() != null && bySku.containsKey(line.getSku())) {
				line.setDiscount(bySku.get(line.getSku()));
			}
		}
	}
}
