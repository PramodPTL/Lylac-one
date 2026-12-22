package com.lylac.erp.jobs.application;

import org.springframework.stereotype.Component;

import com.lylac.erp.jobs.domain.BackgroundJob;

/** Health check of the job pipeline: answers "pong" with the payload. */
@Component
public class PingJobHandler implements JobHandler {

	public static final String TYPE = "erp.ping";

	@Override
	public String type() {
		return TYPE;
	}

	@Override
	public String handle(BackgroundJob job) {
		if ("fail".equals(job.getPayload())) {
			throw new IllegalStateException("asked to fail");
		}
		return "pong " + job.getPayload();
	}
}
