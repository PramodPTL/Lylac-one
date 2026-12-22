package com.lylac.erp.jobs.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.jobs.domain.BackgroundJob;
import com.lylac.erp.jobs.domain.OutboxMessage;
import com.lylac.erp.jobs.infrastructure.BackgroundJobRepository;
import com.lylac.erp.jobs.infrastructure.OutboxMessageRepository;

/**
 * Runs due background jobs and sends outbox messages (plan V1.9). Each job runs in its own
 * transaction under a system context for its business; a failure retries with back-off. Rows are
 * claimed with SKIP LOCKED, so several backend instances do not run the same job twice.
 */
@Component
public class JobWorker {

	private static final Logger LOG = LoggerFactory.getLogger(JobWorker.class);
	private static final int BATCH = 20;

	private final BackgroundJobRepository jobs;
	private final OutboxMessageRepository outbox;
	private final Map<String, JobHandler> handlers;
	private final Map<String, OutboxSender> senders;
	private final TransactionTemplate tx;
	private final boolean enabled;

	public JobWorker(BackgroundJobRepository jobs, OutboxMessageRepository outbox, List<JobHandler> handlers,
			List<OutboxSender> senders, PlatformTransactionManager transactionManager,
			@Value("${lylac.erp.jobs.enabled:true}") boolean enabled) {
		this.jobs = jobs;
		this.outbox = outbox;
		this.handlers = handlers.stream().collect(Collectors.toMap(JobHandler::type, Function.identity()));
		this.senders = senders.stream().collect(Collectors.toMap(OutboxSender::channel, Function.identity()));
		this.tx = new TransactionTemplate(transactionManager);
		this.enabled = enabled;
	}

	@Scheduled(fixedDelayString = "${lylac.erp.jobs.delay-ms:15000}", initialDelay = 30000)
	public void scheduled() {
		if (enabled) {
			runOnce();
		}
	}

	/** Runs every job due now and sends pending messages; returns how many jobs ran. Tests call it directly. */
	public int runOnce() {
		int ran = 0;
		List<Long> claimed = tx.execute(status -> {
			List<BackgroundJob> due = jobs.lockDue(Instant.now(), PageRequest.of(0, BATCH));
			due.forEach(BackgroundJob::start);
			return due.stream().map(BackgroundJob::getId).toList();
		});
		for (Long id : claimed) {
			run(id);
			ran++;
		}
		sendOutbox();
		return ran;
	}

	private void run(Long id) {
		try {
			tx.executeWithoutResult(status -> {
				BackgroundJob job = jobs.findById(id).orElseThrow();
				JobHandler handler = handlers.get(job.getType());
				if (handler == null) {
					throw new IllegalStateException("No handler for job type " + job.getType());
				}
				String result = ErpContextHolder.callAs(ErpContext.system(job.getBusinessId(), null),
						() -> handler.handle(job));
				job.succeed(result);
			});
		} catch (RuntimeException e) {
			LOG.warn("Job {} failed: {}", id, e.getMessage());
			tx.executeWithoutResult(status -> jobs.findById(id).ifPresent(job -> job.fail(e.getMessage())));
		}
	}

	private void sendOutbox() {
		tx.executeWithoutResult(status -> {
			for (OutboxMessage m : outbox.lockPending(PageRequest.of(0, BATCH))) {
				OutboxSender sender = senders.get(m.getChannel());
				try {
					if (sender == null) {
						throw new IllegalStateException("No sender for channel " + m.getChannel());
					}
					sender.send(m);
					m.sent();
				} catch (RuntimeException e) {
					m.failed(e.getMessage());
				}
			}
		});
	}
}
