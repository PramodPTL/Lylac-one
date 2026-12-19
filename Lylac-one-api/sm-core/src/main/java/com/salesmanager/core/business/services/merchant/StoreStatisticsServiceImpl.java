package com.salesmanager.core.business.services.merchant;

import java.util.EnumMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.salesmanager.core.business.repositories.merchant.StoreStatisticsRepository;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

@Service("storeStatisticsService")
public class StoreStatisticsServiceImpl implements StoreStatisticsService {

	private final StoreStatisticsRepository repository;

	public StoreStatisticsServiceImpl(StoreStatisticsRepository repository) {
		this.repository = repository;
	}

	@Override
	public StoreStatistics getByStore(Integer storeId) {
		Map<OrderStatus, Long> orders = new EnumMap<>(OrderStatus.class);
		for (OrderStatus status : OrderStatus.values()) {
			orders.put(status, 0L);
		}
		for (Object[] row : repository.countOrdersByStatus(storeId)) {
			// an order saved without a status has nothing to be counted under
			if (row[0] != null) {
				orders.put((OrderStatus) row[0], ((Number) row[1]).longValue());
			}
		}
		return new StoreStatistics(repository.countProducts(storeId), repository.countListedProducts(storeId),
				repository.countOutOfStockProducts(storeId), orders, repository.countCustomers(storeId));
	}
}
