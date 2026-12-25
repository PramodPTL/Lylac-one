package com.salesmanager.shop.store.facade.email;

import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.utils.EmailTemplatesUtils;

/**
 * The order confirmation e-mails of a checkout: one to the customer, one to the store, and the
 * download instructions when the order has files. They are queued in the outbox from a fresh read
 * of the committed order, in the request's own thread, and the job worker sends them
 * ({@link QueuedEmails}). A slow or failing mail server therefore never touches the checkout, and a
 * failure to build or queue them is logged and never fails the checkout: the order is already saved.
 *
 * <p>Before this, the confirmation was sent by an {@code @Async} method that read the request's own
 * {@code Order} and {@code Customer} entities on another thread while the request went on using the
 * same Hibernate session, which now and then broke the rest of the checkout after the order was
 * saved (a 503 for an order that exists, then 409 on a retry). Off when {@code ORDER_EMAIL_API} is
 * not {@code true}, as before.
 */
@Component
public class OrderConfirmationEmails {

	private static final Logger LOGGER = LoggerFactory.getLogger(OrderConfirmationEmails.class);

	private final QueuedEmails queuedEmails;
	private final EmailTemplatesUtils templates;
	private final OrderService orders;
	private final CustomerService customers;
	private final MerchantStoreService stores;
	private final LanguageService languages;
	private final CoreConfiguration configuration;
	private final TransactionTemplate newTransaction;

	public OrderConfirmationEmails(QueuedEmails queuedEmails, EmailTemplatesUtils templates, OrderService orders,
			CustomerService customers, MerchantStoreService stores, LanguageService languages,
			CoreConfiguration configuration,
			@Qualifier("transactionManager") PlatformTransactionManager transactionManager) {
		this.queuedEmails = queuedEmails;
		this.templates = templates;
		this.orders = orders;
		this.customers = customers;
		this.stores = stores;
		this.languages = languages;
		this.configuration = configuration;
		this.newTransaction = new TransactionTemplate(transactionManager);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	/**
	 * Queues the confirmation e-mails of a saved order. Call it once the order has committed. Never
	 * throws.
	 */
	public void orderPlaced(Long orderId, Integer storeId, Integer languageId, Locale locale) {
		if (!"true".equals(configuration.getProperty("ORDER_EMAIL_API"))) {
			return;
		}
		try {
			newTransaction.executeWithoutResult(status -> {
				try {
					queue(orderId, storeId, languageId, locale);
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
		} catch (RuntimeException e) {
			LOGGER.error("Could not queue the order confirmation e-mails for order {}", orderId, e);
		}
	}

	private void queue(Long orderId, Integer storeId, Integer languageId, Locale locale) throws Exception {
		MerchantStore store = stores.getById(storeId);
		Order order = store == null ? null : orders.getOrder(orderId, store);
		if (order == null) {
			return;
		}
		Language language = languages.getById(languageId);
		Customer customer = order.getCustomerId() == null ? null : customers.getById(order.getCustomerId());
		String contextPath = configuration.getProperty("CONTEXT_PATH");

		String customerEmail = customer != null && StringUtils.isNotBlank(customer.getEmailAddress())
				? customer.getEmailAddress()
				: order.getCustomerEmailAddress();
		if (StringUtils.isNotBlank(customerEmail)) {
			Email email = templates.orderConfirmationEmail(customerEmail, customer, order, locale, language, store,
					contextPath);
			queuedEmails.queue(store, email, "order-confirmation:" + orderId + ":customer");
		}

		if (customer != null && orders.hasDownloadFiles(order)) {
			Email email = templates.orderDownloadEmail(customer, order, store, locale, contextPath);
			queuedEmails.queue(store, email, "order-confirmation:" + orderId + ":download");
		}

		if (StringUtils.isNotBlank(store.getStoreEmailAddress())) {
			Email email = templates.orderConfirmationEmail(store.getStoreEmailAddress().trim(), customer, order, locale,
					language, store, contextPath);
			queuedEmails.queue(store, email, "order-confirmation:" + orderId + ":store");
		}
	}
}
