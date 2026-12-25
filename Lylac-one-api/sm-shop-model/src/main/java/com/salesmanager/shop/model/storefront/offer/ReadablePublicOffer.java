package com.salesmanager.shop.model.storefront.offer;

import java.math.BigDecimal;
import java.util.List;

/** A live offer for shoppers (storefront plan §11.4): no usage counts. */
public record ReadablePublicOffer(String code, String title, String terms, String kind, BigDecimal value,
		BigDecimal minOrder, BigDecimal maxDiscount, String endsAt, List<Long> categoryIds, boolean signInRequired) {
}
