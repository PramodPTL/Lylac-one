package com.lylac.erp.documents.application;

import org.springframework.stereotype.Component;

import com.lylac.erp.jobs.application.JobHandler;
import com.lylac.erp.jobs.domain.BackgroundJob;

/** Makes the PDF of an issued document in the background (plan V9.4); running it twice is harmless. */
@Component
public class DocumentPdfJob implements JobHandler {

	private final DocumentService documents;

	public DocumentPdfJob(DocumentService documents) {
		this.documents = documents;
	}

	@Override
	public String type() {
		return DocumentService.PDF_JOB;
	}

	@Override
	public String handle(BackgroundJob job) {
		documents.makePdf(Long.valueOf(job.getPayload()));
		return "PDF ready for document " + job.getPayload();
	}
}
