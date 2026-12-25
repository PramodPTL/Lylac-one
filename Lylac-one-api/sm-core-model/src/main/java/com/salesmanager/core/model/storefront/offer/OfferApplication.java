package com.salesmanager.core.model.storefront.offer;

import java.math.BigDecimal;
import java.util.Map;

/**
 * An offer worked out for a cart or an order (not stored): the offer, and each line's discount by
 * SKU. The amounts add up to {@code total}. Carried on the order summaries from pricing to
 * placement, so the order stores exactly what the customer was shown.
 */
public record OfferApplication(Long offerId, String code, String title, Map<String, BigDecimal> discountBySku,
		BigDecimal total) {
}
