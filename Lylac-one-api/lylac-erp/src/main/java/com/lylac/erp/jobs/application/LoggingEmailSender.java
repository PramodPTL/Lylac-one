package com.lylac.erp.jobs.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.lylac.erp.jobs.domain.OutboxMessage;

/**
 * LOCAL STAND-IN for the email channel: logs the message instead of sending it. No mail provider
 * account is configured in this build (nothing third-party is connected); a real adapter replaces
 * this bean when one is chosen.
 */
@Component
public class LoggingEmailSender implements OutboxSender {

	private static final Logger LOG = LoggerFactory.getLogger(LoggingEmailSender.class);

	@Override
	public String channel() {
		return "EMAIL";
	}

	@Override
	public void send(OutboxMessage message) {
		LOG.info("[outbox stand-in] email to {}: {}", message.getRecipient(), message.getSubject());
	}
}
