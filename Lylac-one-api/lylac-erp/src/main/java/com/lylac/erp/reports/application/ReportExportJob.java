package com.lylac.erp.reports.application;

import org.springframework.stereotype.Component;

import com.lylac.erp.jobs.application.JobHandler;
import com.lylac.erp.jobs.domain.BackgroundJob;

/** Makes a requested report file in the background (plan V10.2). */
@Component
public class ReportExportJob implements JobHandler {

	private final ReportExportService exports;

	public ReportExportJob(ReportExportService exports) {
		this.exports = exports;
	}

	@Override
	public String type() {
		return ReportExportService.JOB;
	}

	@Override
	public String handle(BackgroundJob job) {
		return exports.make(Long.valueOf(job.getPayload()));
	}
}
