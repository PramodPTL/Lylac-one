package com.lylac.erp.jobs.application;

import com.lylac.erp.jobs.domain.BackgroundJob;

/** Runs one job type. Must be idempotent: a job can run again after a crash (baseline 13.12). */
public interface JobHandler {

	String type();

	/** Does the work and returns a short result text; throws to retry. */
	String handle(BackgroundJob job);
}
