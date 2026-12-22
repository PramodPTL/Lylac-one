package com.lylac.erp.sales.application;

import org.springframework.stereotype.Component;

import com.lylac.erp.inventory.application.OrderFulfilmentListener;

/** Connects the order flow to sales: invoice at dispatch or pickup, credit note when a dispatched order is cancelled. */
@Component
public class OnlineOrderInvoicing implements OrderFulfilmentListener {

	private final SalesService sales;
	private final SalesReturnService returns;

	public OnlineOrderInvoicing(SalesService sales, SalesReturnService returns) {
		this.sales = sales;
		this.returns = returns;
	}

	@Override
	public void onFulfilled(Fulfilment fulfilment) {
		sales.invoiceOrder(fulfilment);
	}

	@Override
	public void onCancelledAfterFulfilment(Integer businessId, Integer branchId, Long orderId) {
		returns.cancelOrder(businessId, branchId, orderId);
	}
}
