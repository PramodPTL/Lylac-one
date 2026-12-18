package com.salesmanager.core.business.modules.integration.payment.impl;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.payments.Payment;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.core.model.payments.Transaction;
import com.salesmanager.core.model.payments.TransactionType;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;
import com.salesmanager.core.model.system.IntegrationConfiguration;
import com.salesmanager.core.model.system.IntegrationModule;
import com.salesmanager.core.modules.integration.IntegrationException;
import com.salesmanager.core.modules.integration.payment.model.PaymentModule;

/**
 * A payment the customer makes to the pharmacy outside the platform (ADR 0008): cash on
 * delivery ({@code cod}) or at the pharmacy's counter ({@code payatpharmacy}). Both module codes
 * use this class. No card, UPI or wallet data is collected and nothing is charged here: the order
 * is recorded with {@link PaymentType#COD} and stays unpaid ({@code ORDERED}) until the pharmacy
 * is paid. Modelled on {@link MoneyOrderPayment}, without its cheque address.
 */
public class OfflinePayment implements PaymentModule {

	@Override
	public void validateModuleConfiguration(IntegrationConfiguration integrationConfiguration,
			MerchantStore store) throws IntegrationException {
		// Nothing to configure beyond enabling the module.
	}

	@Override
	public Transaction initTransaction(MerchantStore store, Customer customer, BigDecimal amount,
			Payment payment, IntegrationConfiguration configuration, IntegrationModule module)
			throws IntegrationException {
		return null;
	}

	@Override
	public Transaction authorize(MerchantStore store, Customer customer, List<ShoppingCartItem> items,
			BigDecimal amount, Payment payment, IntegrationConfiguration configuration,
			IntegrationModule module) throws IntegrationException {
		return record(amount, TransactionType.AUTHORIZE);
	}

	@Override
	public Transaction authorizeAndCapture(MerchantStore store, Customer customer,
			List<ShoppingCartItem> items, BigDecimal amount, Payment payment,
			IntegrationConfiguration configuration, IntegrationModule module)
			throws IntegrationException {
		return record(amount, TransactionType.AUTHORIZECAPTURE);
	}

	@Override
	public Transaction capture(MerchantStore store, Customer customer, Order order,
			Transaction capturableTransaction, IntegrationConfiguration configuration,
			IntegrationModule module) throws IntegrationException {
		return null;
	}

	@Override
	public Transaction refund(boolean partial, MerchantStore store, Transaction transaction,
			Order order, BigDecimal amount, IntegrationConfiguration configuration,
			IntegrationModule module) throws IntegrationException {
		throw new IntegrationException("Refunds of offline payments are made by the pharmacy");
	}

	private static Transaction record(BigDecimal amount, TransactionType type) {
		Transaction transaction = new Transaction();
		transaction.setAmount(amount);
		transaction.setTransactionDate(new Date());
		transaction.setTransactionType(type);
		transaction.setPaymentType(PaymentType.COD);
		return transaction;
	}
}
