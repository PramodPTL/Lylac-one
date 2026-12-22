package com.salesmanager.shop.store.facade.email;

import org.springframework.stereotype.Component;

import com.lylac.erp.jobs.application.OutboxSender;
import com.lylac.erp.jobs.domain.OutboxMessage;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.system.EmailService;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Sends the v1 e-mails queued by {@link QueuedEmails}, with the store's mail settings, from the job
 * worker. An exception leaves the message pending, and the worker tries again (audit BUG-02).
 */
@Component
public class ShopEmailSender implements OutboxSender {

	private final EmailService emailService;
	private final MerchantStoreService stores;

	public ShopEmailSender(EmailService emailService, MerchantStoreService stores) {
		this.emailService = emailService;
		this.stores = stores;
	}

	@Override
	public String channel() {
		return QueuedEmails.CHANNEL;
	}

	@Override
	public void send(OutboxMessage message) {
		QueuedEmails.Payload payload = QueuedEmails.JSON.readValue(message.getBody(), QueuedEmails.Payload.class);
		try {
			MerchantStore store = stores.getByCode(payload.store());
			if (store == null) {
				throw new IllegalStateException("Store " + payload.store() + " no longer exists");
			}
			emailService.sendHtmlEmail(store, payload.email());
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("Could not send e-mail: " + e.getMessage(), e);
		}
	}
}
