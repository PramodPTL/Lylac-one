package com.lylac.erp.jobs.application;

import com.lylac.erp.jobs.domain.OutboxMessage;

/** Sends outbox messages of one channel. Throws to retry. */
public interface OutboxSender {

	String channel();

	void send(OutboxMessage message);
}
