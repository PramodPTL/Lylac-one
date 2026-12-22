package com.salesmanager.shop.store.facade.email;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.jobs.application.JobService;
import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.model.merchant.MerchantStore;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Audit BUG-02: v1 e-mail (Shopizer templates, the store's own mail settings) goes through the
 * transactional outbox that the ERP job worker sends from, instead of being sent inside the request.
 * A slow or unreachable mail server no longer fails or slows the request, and a failed send is retried
 * by the worker ({@link ShopEmailSender}).
 */
@Component
public class QueuedEmails {

	/** Outbox channel of these messages; {@link ShopEmailSender} sends it. */
	public static final String CHANNEL = "SHOP_EMAIL";

	static final ObjectMapper JSON = JsonMapper.builder().build();

	/** What the outbox keeps: the store whose mail settings send it, and the message. */
	record Payload(String store, Email email) {
	}

	private final JobService jobs;

	public QueuedEmails(JobService jobs) {
		this.jobs = jobs;
	}

	/**
	 * Queues the e-mail; the job worker sends it. The same idempotency key is queued once.
	 *
	 * @param idempotencyKey unique per message, for example the reset token it carries
	 */
	@Transactional
	public void queue(MerchantStore store, Email email, String idempotencyKey) {
		String body = JSON.writeValueAsString(new Payload(store.getCode(), email));
		jobs.queueMessage(null, CHANNEL, email.getTo(), truncate(email.getSubject()), body, idempotencyKey);
	}

	private static String truncate(String subject) {
		return subject == null || subject.length() <= 200 ? subject : subject.substring(0, 200);
	}
}
