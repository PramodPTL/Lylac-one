package com.lylac.erp.documents.application;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.documents.domain.DocumentAttachment;
import com.lylac.erp.documents.domain.ErpDocument;
import com.lylac.erp.documents.infrastructure.DocumentAttachmentRepository;
import com.lylac.erp.documents.infrastructure.DocumentRow;
import com.lylac.erp.documents.infrastructure.ErpDocumentRepository;
import com.lylac.erp.jobs.application.JobService;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Issued documents (plan V9.4): sales invoices, credit notes and purchase bills keep the content
 * they were printed with, frozen as JSON with its SHA-256, so a reprint months later shows the
 * same names, prices and tax even if the product, customer or settings changed since. The PDF is
 * made by a background job; a print before the job has run makes it on the spot.
 */
@Service
public class DocumentService {

	public static final String PDF_JOB = "DOCUMENT_PDF";
	private static final ObjectMapper JSON = JsonMapper.builder().build();

	public record Issue(String docType, String sourceType, Long sourceId, Integer branchId, String number,
			LocalDate date, String partyName, BigDecimal amount, DocumentContent content) {
	}

	public record AttachmentRow(Long id, String fileName, String contentType, int sizeBytes, String uploadedBy,
			Instant createdAt) {
	}

	private final ErpDocumentRepository documents;
	private final DocumentAttachmentRepository attachments;
	private final JobService jobs;
	private final AuditService audit;
	private final StoreLogos logos;

	public DocumentService(ErpDocumentRepository documents, DocumentAttachmentRepository attachments, JobService jobs,
			AuditService audit, StoreLogos logos) {
		this.logos = logos;
		this.documents = documents;
		this.attachments = attachments;
		this.jobs = jobs;
		this.audit = audit;
	}

	/** Freezes a document; issuing the same source again returns the document already issued. */
	@Transactional(propagation = Propagation.MANDATORY)
	public ErpDocument issue(Issue in) {
		ErpContext c = ErpContextHolder.current();
		return documents.findByBusinessIdAndDocTypeAndSourceId(c.businessId(), in.docType(), in.sourceId())
				.orElseGet(() -> {
					ErpDocument d = new ErpDocument();
					d.setBusinessId(c.businessId());
					d.setBranchId(in.branchId());
					d.setDocType(in.docType());
					d.setSourceType(in.sourceType());
					d.setSourceId(in.sourceId());
					d.setNumber(in.number());
					d.setDocDate(in.date());
					d.setPartyName(in.partyName());
					d.setAmount(in.amount());
					String json = JSON.writeValueAsString(in.content());
					d.setContent(json);
					d.setContentHash(FileCheck.sha256(json.getBytes(StandardCharsets.UTF_8)));
					d.setPdfStatus("PENDING");
					d.setIssuedBy(c.userName());
					d = documents.save(d);
					jobs.enqueue(PDF_JOB, String.valueOf(d.getId()), "document-pdf:" + d.getId(), c.businessId(), null);
					return d;
				});
	}

	/** Sort keys of the document list (ADR 0050); the default is the newest first. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("date", org.springframework.data.domain.Sort.Direction.DESC, "docDate")
			.and("number", "number").and("party", "partyName").and("amount", "amount");

	/** One page of the branch's documents (100 a page by default). */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<DocumentRow> page(String q, String docType, LocalDate from, LocalDate to, com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		String pattern = "%" + (q == null ? "" : q.trim().toLowerCase().replace("%", "").replace("_", "")) + "%";
		return documents.page(c.businessId(), c.branchId(), docType == null ? "" : docType,
				from == null ? LocalDate.of(2000, 1, 1) : from, to == null ? LocalDate.of(9999, 12, 31) : to, pattern,
				com.lylac.erp.common.web.ErpPaging.pageable(request, 100, SORTS));
	}

	@Transactional(readOnly = true)
	public List<DocumentRow> search(String q, String docType, LocalDate from, LocalDate to, int page) {
		ErpContext c = ErpContextHolder.current();
		String pattern = "%" + (q == null ? "" : q.trim().toLowerCase().replace("%", "").replace("_", "")) + "%";
		return documents.search(c.businessId(), c.branchId(), docType == null ? "" : docType,
				from == null ? LocalDate.of(2000, 1, 1) : from, to == null ? LocalDate.of(9999, 12, 31) : to, pattern,
				PageRequest.of(Math.max(0, page), 100));
	}

	@Transactional(readOnly = true)
	public ErpDocument get(Long id) {
		ErpContext c = ErpContextHolder.current();
		ErpDocument d = documents.findByBusinessIdAndId(c.businessId(), id)
				.orElseThrow(() -> ErpException.notFound("Document"));
		if (!c.canActIn(d.getBranchId())) {
			throw ErpException.notFound("Document");
		}
		return d;
	}

	/**
	 * The document issued for a source record (for example a sales invoice) of this business at a
	 * branch, if any. Used to serve a customer their own order's invoice (customer frontend 4.2).
	 */
	@Transactional(readOnly = true)
	public Optional<ErpDocument> issued(String docType, Long sourceId, Integer branchId) {
		ErpContext c = ErpContextHolder.current();
		return documents.findByBusinessIdAndDocTypeAndSourceId(c.businessId(), docType, sourceId)
				.filter(d -> branchId != null && branchId.equals(d.getBranchId()) && c.canActIn(d.getBranchId()));
	}

	/** The frozen content, after checking it still matches the hash taken when it was issued. */
	@Transactional(readOnly = true)
	public DocumentContent content(ErpDocument d) {
		if (!FileCheck.sha256(d.getContent().getBytes(StandardCharsets.UTF_8)).equals(d.getContentHash())) {
			throw ErpException.conflict("DOCUMENT_CHANGED", "Document " + d.getNumber() + " no longer matches what was issued");
		}
		return JSON.readValue(d.getContent(), DocumentContent.class);
	}

	/** The original PDF; made now if the job has not run yet. */
	@Transactional
	public byte[] pdf(Long id) {
		ErpDocument d = get(id);
		if (!"READY".equals(d.getPdfStatus()) || d.getPdf() == null) {
			makePdf(d);
		}
		return d.getPdf();
	}

	/** A copy marked as a reprint, counted and audited. */
	@Transactional
	public byte[] reprint(Long id, boolean thermal) {
		ErpDocument d = get(id);
		d.setPrintCount(d.getPrintCount() + 1);
		audit.record("Document", d.getId(), "REPRINT", null, Map.of("number", d.getNumber(), "copy", d.getPrintCount()));
		return print(content(d), thermal, "REPRINT - COPY " + d.getPrintCount());
	}

	/** Lays out a document, with the store's logo where the layout has one. */
	public byte[] print(DocumentContent content, boolean thermal, String stamp) {
		byte[] logo = thermal || content.bill() == null ? null : logos.read(content.bill().logo());
		return DocumentPdf.render(content, thermal, stamp, logo);
	}

	/** Called by the PDF job, in a system context for the document's business. */
	@Transactional
	public void makePdf(Long id) {
		ErpContext c = ErpContextHolder.current();
		ErpDocument d = documents.findByBusinessIdAndId(c.businessId(), id)
				.orElseThrow(() -> new IllegalStateException("No document " + id));
		if (!"READY".equals(d.getPdfStatus())) {
			makePdf(d);
		}
	}

	private void makePdf(ErpDocument d) {
		try {
			d.setPdf(print(content(d), false, null));
			d.setPdfStatus("READY");
			d.setPdfError(null);
		} catch (RuntimeException e) {
			d.setPdfStatus("FAILED");
			d.setPdfError(e.getMessage() == null ? e.getClass().getSimpleName()
					: e.getMessage().substring(0, Math.min(300, e.getMessage().length())));
			throw e;
		}
	}

	// ---------------------------------------------------------------- attachments

	@Transactional
	public AttachmentRow attach(Long documentId, String fileName, byte[] content) {
		ErpContext c = ErpContextHolder.current();
		ErpDocument d = get(documentId);
		String type = FileCheck.check(fileName, content);
		DocumentAttachment a = new DocumentAttachment();
		a.setBusinessId(c.businessId());
		a.setBranchId(d.getBranchId());
		a.setDocumentId(d.getId());
		a.setFileName(fileName.trim());
		a.setContentType(type);
		a.setSizeBytes(content.length);
		a.setSha256(FileCheck.sha256(content));
		a.setData(content);
		a.setUploadedBy(c.userName());
		a = attachments.save(a);
		audit.record("Document", d.getId(), "ATTACH", null, Map.of("file", a.getFileName(), "bytes", content.length));
		return new AttachmentRow(a.getId(), a.getFileName(), a.getContentType(), a.getSizeBytes(), a.getUploadedBy(),
				a.getCreatedAt());
	}

	@Transactional(readOnly = true)
	public List<AttachmentRow> attachments(Long documentId) {
		ErpContext c = ErpContextHolder.current();
		ErpDocument d = get(documentId);
		return attachments.list(c.businessId(), d.getId()).stream()
				.map(r -> new AttachmentRow((Long) r[0], (String) r[1], (String) r[2], (Integer) r[3], (String) r[4],
						(Instant) r[5]))
				.toList();
	}

	@Transactional(readOnly = true)
	public DocumentAttachment attachment(Long documentId, Long attachmentId) {
		ErpContext c = ErpContextHolder.current();
		ErpDocument d = get(documentId);
		return attachments.findByBusinessIdAndDocumentIdAndId(c.businessId(), d.getId(), attachmentId)
				.orElseThrow(() -> ErpException.notFound("Attachment"));
	}
}
