package com.salesmanager.shop.model.storefront.offer;

import java.math.BigDecimal;

/**
 * The code a cart holds (storefront plan §11.4): its discount while valid; when it has stopped
 * working, why ({@code errorCode} and words) and, for a minimum order, how much more is needed.
 */
public record ReadableCartOffer(String code, String title, BigDecimal discount, boolean valid, String errorCode,
		String message, BigDecimal amountToUnlock) {
}
