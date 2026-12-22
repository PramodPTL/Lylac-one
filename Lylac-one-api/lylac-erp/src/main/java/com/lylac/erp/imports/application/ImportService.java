package com.lylac.erp.imports.application;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.imports.domain.ImportJob;
import com.lylac.erp.imports.infrastructure.ImportJobRepository;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Data import (plan V9.5): a file is first checked row by row (a dry run: nothing changes) and kept
 * with its error report; only a file with no errors can be committed, and the commit runs every row
 * in one transaction, so it brings in all rows or none. Each file is committed at most once.
 */
@Service
public class ImportService {

	public static final int MAX_ROWS = 5000;
	public static final int MAX_BYTES = 2 * 1024 * 1024;
	private static final ObjectMapper JSON = JsonMapper.builder().build();

	private final ImportJobRepository jobs;
	private final Map<String, Importer> importers;
	private final AuditService audit;

	public ImportService(ImportJobRepository jobs, List<Importer> importers, AuditService audit) {
		this.jobs = jobs;
		this.importers = importers.stream().collect(Collectors.toMap(Importer::kind, Function.identity()));
		this.audit = audit;
	}

	public Importer importer(String kind) {
		Importer i = kind == null ? null : importers.get(kind.toUpperCase());
		if (i == null) {
			throw ErpException.invalid("Import kind must be one of " + String.join(", ", importers.keySet()));
		}
		return i;
	}

	/** The header line of a template file for a kind. */
	public String template(String kind) {
		return Csv.line(importer(kind).columns());
	}

	/** Checks a file and keeps it with its report. Nothing else changes. */
	@Transactional
	public ImportJob check(String kind, String fileName, String content) {
		ErpContext c = ErpContextHolder.current();
		Importer importer = importer(kind);
		if (content == null || content.isBlank()) {
			throw ErpException.invalid("The file is empty");
		}
		if (content.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			throw ErpException.invalid("The file is larger than 2 MB; split it into smaller files");
		}
		ImportJob job = new ImportJob();
		job.setBusinessId(c.businessId());
		job.setBranchId(c.branchId());
		job.setKind(importer.kind());
		job.setFileName(fileName == null ? null : fileName.substring(0, Math.min(200, fileName.length())));
		job.setContent(content);
		job.setCreatedBy(c.userName());
		List<Importer.RowError> errors = new ArrayList<>();
		List<Map<String, String>> rows = rows(content, importer, errors);
		if (errors.isEmpty()) {
			errors.addAll(importer.check(rows));
		}
		job.setRowCount(rows.size());
		job.setErrorCount(errors.size());
		job.setErrors(JSON.writeValueAsString(errors));
		job.setStatus(errors.isEmpty() ? ImportJob.VALID : ImportJob.INVALID);
		job = jobs.save(job);
		audit.record("ImportJob", job.getId(), "CHECK", null,
				Map.of("kind", job.getKind(), "rows", rows.size(), "errors", errors.size()));
		return job;
	}

	/**
	 * Brings a checked file in. The rows are checked again first, since data may have changed since
	 * the dry run; any problem then, or any failure while importing, leaves nothing imported.
	 */
	@Transactional
	public ImportJob commit(Long id) {
		ErpContext c = ErpContextHolder.current();
		ImportJob job = jobs.lock(c.businessId(), id).orElseThrow(() -> ErpException.notFound("Import"));
		if (!c.canActIn(job.getBranchId())) {
			throw ErpException.notFound("Import");
		}
		if (ImportJob.COMMITTED.equals(job.getStatus())) {
			throw ErpException.conflict("ALREADY_IMPORTED", "This file was imported on " + job.getCommittedAt());
		}
		if (!ImportJob.VALID.equals(job.getStatus())) {
			throw ErpException.conflict("HAS_ERRORS", "Fix the " + job.getErrorCount() + " errors and check the file again");
		}
		Importer importer = importer(job.getKind());
		List<Importer.RowError> errors = new ArrayList<>();
		List<Map<String, String>> rows = rows(job.getContent(), importer, errors);
		errors.addAll(importer.check(rows));
		if (!errors.isEmpty()) {
			throw ErpException.conflict("HAS_ERRORS", "The file no longer passes its checks: " + errors.get(0).message()
					+ " (row " + errors.get(0).row() + "); check it again");
		}
		String result = importer.commit(job.getId(), rows);
		job.setStatus(ImportJob.COMMITTED);
		job.setResult(result);
		job.setCommittedAt(Instant.now());
		job.setCommittedBy(c.userName());
		audit.record("ImportJob", job.getId(), "COMMIT", null, Map.of("kind", job.getKind(), "result", result));
		return job;
	}

	@Transactional(readOnly = true)
	public ImportJob get(Long id) {
		ErpContext c = ErpContextHolder.current();
		ImportJob job = jobs.findByBusinessIdAndId(c.businessId(), id).orElseThrow(() -> ErpException.notFound("Import"));
		if (!c.canActIn(job.getBranchId())) {
			throw ErpException.notFound("Import");
		}
		return job;
	}

	@Transactional(readOnly = true)
	public List<ImportJob> list() {
		ErpContext c = ErpContextHolder.current();
		return jobs.list(c.businessId(), c.branchId(), PageRequest.of(0, 50));
	}

	public List<Importer.RowError> errors(ImportJob job) {
		return job.getErrors() == null ? List.of() : JSON.readValue(job.getErrors(), new TypeReference<List<Importer.RowError>>() {
		});
	}

	/** The error report as a CSV file: row, column, problem. */
	@Transactional(readOnly = true)
	public String errorReport(Long id) {
		StringBuilder b = new StringBuilder(Csv.line(List.of("row", "column", "problem")));
		for (Importer.RowError e : errors(get(id))) {
			b.append(Csv.line(List.of(e.row(), e.column(), e.message())));
		}
		return b.toString();
	}

	private static List<Map<String, String>> rows(String content, Importer importer, List<Importer.RowError> errors) {
		List<List<String>> raw;
		try {
			raw = Csv.parse(content);
		} catch (IllegalArgumentException e) {
			errors.add(new Importer.RowError(0, "", "The file is not valid CSV: " + e.getMessage()));
			return List.of();
		}
		if (raw.isEmpty()) {
			errors.add(new Importer.RowError(1, "", "The file has no header line"));
			return List.of();
		}
		List<Map<String, String>> rows = Csv.records(raw);
		Set<String> header = new HashSet<>(rows.isEmpty() ? Csv.records(List.of(raw.get(0), raw.get(0))).get(0).keySet()
				: rows.get(0).keySet());
		for (String col : importer.required()) {
			if (!header.contains(col)) {
				errors.add(new Importer.RowError(1, col, "The column " + col + " is missing"));
			}
		}
		if (rows.isEmpty()) {
			errors.add(new Importer.RowError(2, "", "The file has no rows after the header"));
		}
		if (rows.size() > MAX_ROWS) {
			errors.add(new Importer.RowError(MAX_ROWS + 2, "", "A file can have at most " + MAX_ROWS + " rows"));
		}
		return errors.isEmpty() ? rows : List.of();
	}
}
