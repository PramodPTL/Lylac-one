package com.lylac.erp.jobs.application;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.jobs.domain.BackgroundJob;
import com.lylac.erp.jobs.domain.OutboxMessage;
import com.lylac.erp.jobs.infrastructure.BackgroundJobRepository;
import com.lylac.erp.jobs.infrastructure.OutboxMessageRepository;

/** Enqueues background jobs and outbox messages; both are idempotent by key. */
@Service
public class JobService {

	private final BackgroundJobRepository jobs;
	private final OutboxMessageRepository outbox;

	public JobService(BackgroundJobRepository jobs, OutboxMessageRepository outbox) {
		this.jobs = jobs;
		this.outbox = outbox;
	}

	@Transactional
	public BackgroundJob enqueue(String type, String payload, String idempotencyKey, Integer businessId, Instant runAt) {
		return jobs.findByIdempotencyKey(idempotencyKey).orElseGet(() -> {
			BackgroundJob job = new BackgroundJob();
			job.setType(type);
			job.setPayload(payload);
			job.setIdempotencyKey(idempotencyKey);
			job.setBusinessId(businessId);
			if (runAt != null) {
				job.setNextRunAt(runAt);
			}
			return jobs.save(job);
		});
	}

	/** Writes an outbox message inside the caller's transaction (it must already exist). */
	@Transactional(propagation = Propagation.MANDATORY)
	public OutboxMessage queueMessage(Integer businessId, String channel, String recipient, String subject, String body,
			String idempotencyKey) {
		return outbox.findByIdempotencyKey(idempotencyKey).orElseGet(() -> {
			OutboxMessage m = new OutboxMessage();
			m.setBusinessId(businessId);
			m.setChannel(channel);
			m.setRecipient(recipient);
			m.setSubject(subject);
			m.setBody(body);
			m.setIdempotencyKey(idempotencyKey);
			try {
				return outbox.save(m);
			} catch (DataIntegrityViolationException e) {
				return outbox.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
			}
		});
	}

	/** One page of the business's jobs, newest first (100 a page by default). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<BackgroundJob> page(Integer businessId, com.lylac.erp.common.web.ErpPaging.Request request) {
		return jobs.findByBusinessId(businessId, com.lylac.erp.common.web.ErpPaging.pageable(request, 100, com.lylac.erp.common.web.ErpPaging.Sorts.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id")));
	}

	@Transactional(readOnly = true)
	public List<BackgroundJob> recent(Integer businessId) {
		return jobs.findByBusinessIdOrderByIdDesc(businessId, PageRequest.of(0, 100));
	}
}
