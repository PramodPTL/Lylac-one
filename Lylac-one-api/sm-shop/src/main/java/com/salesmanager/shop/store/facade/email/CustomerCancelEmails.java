package com.salesmanager.shop.store.facade.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderCancelledByCustomerEvent;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.shop.utils.EmailTemplatesUtils;
import com.salesmanager.shop.utils.LocaleUtils;

/**
 * Customer frontend 4.3, decision D8: e-mails the store when a customer cancelled their own order,
 * so the staff do not prepare it. Queued in the outbox after the cancel has committed, like the
 * customer's status e-mail ({@link OrderStatusEmails}); a failure is logged and never undoes the
 * cancel. Off when {@code ORDER_EMAIL_API} is not {@code true}.
 */
@Component
public class CustomerCancelEmails {

	private static final Logger LOGGER = LoggerFactory.getLogger(CustomerCancelEmails.class);

	private final QueuedEmails queuedEmails;
	private final EmailTemplatesUtils templates;
	private final OrderService orders;
	private final MerchantStoreService stores;
	private final CoreConfiguration configuration;
	private final TransactionTemplate newTransaction;

	public CustomerCancelEmails(QueuedEmails queuedEmails, EmailTemplatesUtils templates, OrderService orders,
			MerchantStoreService stores, CoreConfiguration configuration,
			@Qualifier("transactionManager") PlatformTransactionManager transactionManager) {
		this.queuedEmails = queuedEmails;
		this.templates = templates;
		this.orders = orders;
		this.stores = stores;
		this.configuration = configuration;
		this.newTransaction = new TransactionTemplate(transactionManager);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onCancelled(OrderCancelledByCustomerEvent event) {
		if (!"true".equals(configuration.getProperty("ORDER_EMAIL_API"))) {
			return;
		}
		try {
			newTransaction.executeWithoutResult(status -> queue(event));
		} catch (RuntimeException e) {
			LOGGER.error("Could not queue the store e-mail for the customer's cancel of order {}", event.orderId(), e);
		}
	}

	void queue(OrderCancelledByCustomerEvent event) {
		MerchantStore store = stores.getById(event.storeId());
		Order order = store == null ? null : orders.getOrder(event.orderId(), store);
		if (order == null) {
			return;
		}
		Email email = templates.customerCancelStoreEmail(order, store, event.reasonLabel(), event.note(),
				LocaleUtils.getLocale(store), configuration.getProperty("CONTEXT_PATH"));
		if (email == null) {
			return;
		}
		queuedEmails.queue(store, email, "order-cancel-store:" + event.orderId());
	}
}
