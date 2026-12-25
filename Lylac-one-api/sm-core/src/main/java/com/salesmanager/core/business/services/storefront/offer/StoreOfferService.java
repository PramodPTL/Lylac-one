package com.salesmanager.core.business.services.storefront.offer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.OfferRefusedException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.storefront.offer.OrderProductDiscountRepository;
import com.salesmanager.core.business.repositories.storefront.offer.StoreOfferRedemptionRepository;
import com.salesmanager.core.business.repositories.storefront.offer.StoreOfferRepository;
import com.salesmanager.core.business.services.storefront.PromotionGuard;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;
import com.salesmanager.core.model.storefront.offer.OfferApplication;
import com.salesmanager.core.model.storefront.offer.OrderProductDiscount;
import com.salesmanager.core.model.storefront.offer.StoreOffer;
import com.salesmanager.core.model.storefront.offer.StoreOfferRedemption;

/**
 * Offer codes (storefront plan §9.2, ADR 0045): works out an offer for a cart's lines, takes and
 * gives back uses, and keeps each order line's discount for the GST invoice. One code per pharmacy
 * order. Everything here is the store's own: a code is looked up by store and code, and another
 * store's code reads as unknown.
 */
@Service
public class StoreOfferService {

	public static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a");

	/** A line of a cart or order, as the offer sees it. */
	public record Line(String sku, Long productId, BigDecimal value, Set<Long> categoryPath, boolean promotable) {
	}

	/** What an offer gives this cart: valid with its application, or refused with a code and words. */
	public record Evaluation(StoreOffer offer, boolean valid, String errorCode, String message,
			BigDecimal amountToUnlock, OfferApplication application) {

		static Evaluation refused(StoreOffer offer, String errorCode, String message) {
			return new Evaluation(offer, false, errorCode, message, null, null);
		}
	}

	private final StoreOfferRepository offers;
	private final StoreOfferRedemptionRepository redemptions;
	private final OrderProductDiscountRepository lineDiscounts;
	private final PromotionGuard guard;
	private final StorefrontFeatures features;

	public StoreOfferService(StoreOfferRepository offers, StoreOfferRedemptionRepository redemptions,
			OrderProductDiscountRepository lineDiscounts, PromotionGuard guard, StorefrontFeatures features) {
		this.offers = offers;
		this.redemptions = redemptions;
		this.lineDiscounts = lineDiscounts;
		this.guard = guard;
		this.features = features;
	}

	public boolean enabled() {
		return features.offers();
	}

	@Transactional(readOnly = true)
	public Optional<StoreOffer> find(MerchantStore store, String code) {
		if (store == null || StringUtils.isBlank(code)) {
			return Optional.empty();
		}
		return offers.findByStoreAndCode(store.getId(), code.trim());
	}

	/** The cart's lines with what the offer needs to know about each: value, category path, guard. */
	@Transactional(readOnly = true)
	public List<Line> lines(Collection<ShoppingCartItem> items) {
		List<ShoppingCartItem> list = items.stream().filter(i -> i.getProduct() != null).toList();
		Set<Long> promotable = guard.promotable(list.stream().map(i -> i.getProduct().getId()).toList());
		List<Line> out = new ArrayList<>();
		for (ShoppingCartItem item : list) {
			BigDecimal price = item.getItemPrice() == null ? BigDecimal.ZERO : item.getItemPrice();
			BigDecimal value = OfferMath.money(price.multiply(BigDecimal.valueOf(item.getQuantity())));
			Product product = item.getProduct();
			out.add(new Line(item.getSku(), product.getId(), value, categoryPath(product),
					promotable.contains(product.getId())));
		}
		return out;
	}

	/** Every category of the product and each of their parents, from the stored lineage ("/1/5/"). */
	static Set<Long> categoryPath(Product product) {
		Set<Long> path = new java.util.HashSet<>();
		if (product.getCategories() == null) {
			return path;
		}
		for (Category c : product.getCategories()) {
			if (c.getId() != null) {
				path.add(c.getId());
			}
			if (c.getLineage() != null) {
				for (String part : c.getLineage().split("/")) {
					if (StringUtils.isNumeric(part)) {
						path.add(Long.valueOf(part));
					}
				}
			}
			for (Category p = c.getParent(); p != null && p.getId() != null; p = p.getParent()) {
				path.add(p.getId());
			}
		}
		return path;
	}

	/**
	 * Works the code out for these lines now. Refuses, in this order: unknown or another store's
	 * code, ended or not started, sign-in needed, no uses left, the customer's uses spent, minimum
	 * order not met (with the amount still needed), no eligible line.
	 */
	@Transactional(readOnly = true)
	public Evaluation evaluate(MerchantStore store, String code, List<Line> lines, Long customerId, Instant now) {
		Optional<StoreOffer> found = find(store, code);
		if (found.isEmpty()) {
			return Evaluation.refused(null, "OFFER_NOT_FOUND", "This code is not valid at this pharmacy.");
		}
		StoreOffer offer = found.get();
		if (offer.getStatus() == StoreOffer.Status.ENDED || !now.isBefore(offer.getEndsAt().plusSeconds(60))) {
			return Evaluation.refused(offer, "OFFER_ENDED", "This offer has ended.");
		}
		if (now.isBefore(offer.getStartsAt())) {
			return Evaluation.refused(offer, "OFFER_NOT_STARTED",
					"This offer starts on " + DAY.format(LocalDateTime.ofInstant(offer.getStartsAt(), INDIA)) + ".");
		}
		if (offer.getCustomerLimit() != null && customerId == null) {
			return Evaluation.refused(offer, "OFFER_SIGN_IN", "Sign in to use this offer.");
		}
		if (offer.getTotalLimit() != null && offer.getUsedCount() >= offer.getTotalLimit()) {
			return Evaluation.refused(offer, "OFFER_USED_UP", "This offer has been used up.");
		}
		if (offer.getCustomerLimit() != null && redemptions.usesByCustomer(offer.getId(), customerId) >= offer.getCustomerLimit()) {
			return Evaluation.refused(offer, "OFFER_CUSTOMER_LIMIT", "You have already used this offer.");
		}
		BigDecimal goods = OfferMath.sum(lines.stream().map(Line::value).toList());
		if (offer.getMinOrder() != null && goods.compareTo(offer.getMinOrder()) < 0) {
			BigDecimal more = offer.getMinOrder().subtract(goods);
			return new Evaluation(offer, false, "OFFER_MIN_ORDER", "Add ₹" + more.toPlainString() + " more to use this offer.",
					more, null);
		}
		List<Line> eligible = lines.stream().filter(l -> l.promotable() && inCategories(offer, l)
				&& l.value().signum() > 0).toList();
		if (eligible.isEmpty()) {
			return Evaluation.refused(offer, "OFFER_NO_ELIGIBLE_ITEMS",
					"No item in your cart can take this offer. It is not valid on prescription medicines.");
		}
		List<BigDecimal> amounts = OfferMath.discounts(eligible.stream().map(Line::value).toList(),
				offer.getKind() == StoreOffer.Kind.PERCENT, offer.getValue(), offer.getMaxDiscount());
		Map<String, BigDecimal> bySku = new LinkedHashMap<>();
		for (int i = 0; i < eligible.size(); i++) {
			if (amounts.get(i).signum() > 0) {
				bySku.merge(eligible.get(i).sku(), amounts.get(i), BigDecimal::add);
			}
		}
		BigDecimal total = OfferMath.sum(amounts);
		OfferApplication application = new OfferApplication(offer.getId(), offer.getCode(), offer.getTitle(), bySku, total);
		return new Evaluation(offer, true, null, null, null, application);
	}

	private static boolean inCategories(StoreOffer offer, Line line) {
		if (offer.getCategoryIds() == null || offer.getCategoryIds().isEmpty()) {
			return true;
		}
		return offer.getCategoryIds().stream().anyMatch(line.categoryPath()::contains);
	}

	/**
	 * Inside the checkout's transaction, once the order and its lines are saved: takes one use (none
	 * left refuses the whole order), records the redemption and each line's discount.
	 */
	@Transactional
	public void redeem(MerchantStore store, Order order, Long customerId, OfferApplication application)
			throws ServiceException {
		StoreOffer offer = offers.findByIdAndMerchantId(application.offerId(), store.getId())
				.orElseThrow(() -> new OfferRefusedException("OFFER_NOT_FOUND", "This code is not valid at this pharmacy."));
		if (offers.takeUse(offer.getId()) != 1) {
			throw new OfferRefusedException("OFFER_USED_UP", "This offer has been used up.");
		}
		if (offer.getCustomerLimit() != null && customerId != null
				&& redemptions.usesByCustomer(offer.getId(), customerId) >= offer.getCustomerLimit()) {
			throw new OfferRefusedException("OFFER_CUSTOMER_LIMIT", "You have already used this offer.");
		}
		StoreOfferRedemption r = new StoreOfferRedemption();
		r.setOfferId(offer.getId());
		r.setMerchantId(store.getId());
		r.setOrderId(order.getId());
		r.setCustomerId(customerId);
		r.setAmount(application.total());
		r.setCreatedAt(Instant.now());
		redemptions.save(r);
		Map<String, BigDecimal> left = new LinkedHashMap<>(application.discountBySku());
		List<OrderProductDiscount> rows = new ArrayList<>();
		for (OrderProduct op : order.getOrderProducts()) {
			BigDecimal amount = left.remove(op.getSku());
			if (amount != null && amount.signum() > 0) {
				rows.add(new OrderProductDiscount(op.getId(), offer.getId(), amount));
			}
		}
		lineDiscounts.saveAll(rows);
	}

	/** An order cancelled before delivery gives its use back; a refund after delivery does not. */
	@Transactional
	public void release(Order order) {
		if (order == null || order.getId() == null) {
			return;
		}
		redemptions.findByOrderId(order.getId())
				.filter(r -> r.getStatus() == StoreOfferRedemption.Status.USED)
				.ifPresent(r -> {
					r.setStatus(StoreOfferRedemption.Status.RELEASED);
					r.setReleasedAt(Instant.now());
					redemptions.save(r);
					offers.giveUseBack(r.getOfferId());
				});
	}

	@Transactional(readOnly = true)
	public Optional<StoreOfferRedemption> redemption(Long orderId) {
		return orderId == null ? Optional.empty() : redemptions.findByOrderId(orderId);
	}

	/** Each order line's discount by order line id; lines without one are left out. */
	@Transactional(readOnly = true)
	public Map<Long, BigDecimal> lineDiscounts(Collection<Long> orderProductIds) {
		if (orderProductIds == null || orderProductIds.isEmpty()) {
			return Map.of();
		}
		return lineDiscounts.findByOrderProductIdIn(orderProductIds).stream()
				.collect(Collectors.toMap(OrderProductDiscount::getOrderProductId, OrderProductDiscount::getAmount));
	}
}
