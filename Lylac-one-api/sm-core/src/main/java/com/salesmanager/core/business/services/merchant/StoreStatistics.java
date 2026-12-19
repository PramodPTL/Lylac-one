package com.salesmanager.core.business.services.merchant;

import java.util.Map;

import com.salesmanager.core.model.order.orderstatus.OrderStatus;

public record StoreStatistics(long products, long listedProducts, long outOfStockProducts,
		Map<OrderStatus, Long> ordersByStatus, long customers) {
}
