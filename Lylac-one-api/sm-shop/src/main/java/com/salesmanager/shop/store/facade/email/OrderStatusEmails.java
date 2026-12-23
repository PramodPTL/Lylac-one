package com.salesmanager.shop.store.facade.email;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.order.OrderStatusChangedEvent;
import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.shop.utils.EmailTemplatesUtils;
import com.salesmanager.shop.utils.LocaleUtils;

/**
 * Audit GAP-03: e-mails the customer when their order moves to a new status, including a
 * cancellation, whether a pharmacy admin or the ERP changed it. The message is queued in the
 * outbox after the status change has committed, and the job worker sends it ({@link QueuedEmails});
 * a failure here is logged and never undoes the status change. Off when {@code ORDER_EMAIL_API} is
 * not {@code true}, like the order confirmation.
 */
@Component
public class OrderStatusEmails {

	private static final Logger LOGGER = LoggerFactory.getLogger(OrderStatusEmails.class);

	private final QueuedEmails queuedEmails;
	private final EmailTemplatesUtils templates;
	private final OrderService orders;
	private final MerchantStoreService stores;
	private final CoreConfiguration configuration;
	private final TransactionTemplate newTransaction;
	private final Environment environment;

	public OrderStatusEmails(QueuedEmails queuedEmails, EmailTemplatesUtils templates, OrderService orders,
			MerchantStoreService stores, CoreConfiguration configuration,
			@Qualifier("transactionManager") PlatformTransactionManager transactionManager,
			Environment environment) {
		// From the Environment, not @Value: the legacy PropertyPlaceholderConfigurer of
		// shopizer-core-config.xml resolves @Value without the Spring Boot property sources.
		this.environment = environment;
		this.queuedEmails = queuedEmails;
		this.templates = templates;
		this.orders = orders;
		this.stores = stores;
		this.configuration = configuration;
		this.newTransaction = new TransactionTemplate(transactionManager);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onStatusChanged(OrderStatusChangedEvent event) {
		if (!"true".equals(configuration.getProperty("ORDER_EMAIL_API"))) {
			return;
		}
		try {
			newTransaction.executeWithoutResult(status -> queue(event));
		} catch (RuntimeException e) {
			LOGGER.error("Could not queue the status e-mail for order {}", event.orderId(), e);
		}
	}

	private void queue(OrderStatusChangedEvent event) {
		MerchantStore store = stores.getById(event.storeId());
		Order order = store == null ? null : orders.getOrder(event.orderId(), store);
		if (order == null) {
			return;
		}
		Locale locale = LocaleUtils.getLocale(store);
		Email email = templates.orderStatusEmail(order, store, locale, configuration.getProperty("CONTEXT_PATH"),
				// The storefront's address for the order link (customer frontend 5.3); empty sends no link.
				environment.getProperty("lylac.storefront.url", ""));
		if (email == null) {
			return;
		}
		queuedEmails.queue(store, email, "order-status:" + event.orderId() + ":" + event.to().name() + ":"
				+ (event.changedAt() == null ? 0 : event.changedAt().getTime()));
	}
}
