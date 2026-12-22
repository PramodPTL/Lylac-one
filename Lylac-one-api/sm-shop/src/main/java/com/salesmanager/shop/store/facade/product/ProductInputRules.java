package com.salesmanager.shop.store.facade.product;

import java.math.BigDecimal;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.shop.store.api.exception.RestApiException;

/**
 * What a product write must carry (QA-BUG-002): a SKU, and no negative price or stock quantity.
 * Each broken rule is a 400 naming the field.
 */
final class ProductInputRules {

	private ProductInputRules() {
	}

	static void requireSku(String sku) {
		if (StringUtils.isBlank(sku)) {
			throw new RestApiException("400", "sku is required");
		}
	}

	static void requirePrice(BigDecimal price) {
		if (price != null && price.signum() < 0) {
			throw new RestApiException("400", "price cannot be negative");
		}
	}

	/** A price sent as text: blank means not sent. */
	static void requirePrice(String price) {
		if (StringUtils.isBlank(price)) {
			return;
		}
		BigDecimal value;
		try {
			value = new BigDecimal(price.trim());
		} catch (NumberFormatException e) {
			throw new RestApiException("400", "price must be a number");
		}
		requirePrice(value);
	}

	static void requireQuantity(int quantity) {
		if (quantity < 0) {
			throw new RestApiException("400", "quantity cannot be negative");
		}
	}
}
