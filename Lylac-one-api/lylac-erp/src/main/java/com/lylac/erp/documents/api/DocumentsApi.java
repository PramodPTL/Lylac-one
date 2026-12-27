package com.lylac.erp.documents.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.documents.application.DocumentContent;
import com.lylac.erp.documents.application.DocumentService;
import com.lylac.erp.documents.domain.DocumentAttachment;
import com.lylac.erp.documents.domain.ErpDocument;
import com.lylac.erp.documents.infrastructure.DocumentRow;
import com.lylac.erp.entitlement.domain.ErpFeatures;

/** Issued documents: search, the frozen content, the original PDF, reprints and attachments (plan V9.4). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/documents")
@RequiresFeature(ErpFeatures.DOCUMENTS)
@RequiresErpPermission(ErpPermissions.DOCUMENTS_VIEW)
public class DocumentsApi {

	private final DocumentService documents;

	public DocumentsApi(DocumentService documents) {
		this.documents = documents;
	}

	public record DocumentView(Long id, Integer branchId, String docType, String sourceType, Long sourceId,
			String number, LocalDate docDate, String partyName, BigDecimal amount, String pdfStatus, int printCount,
			String issuedBy, Instant issuedAt, String contentHash, DocumentContent content,
			List<DocumentService.AttachmentRow> attachments) {
	}

	public record AttachmentInput(String fileName, String data) {
	}

	@GetMapping
	public List<DocumentRow> search(@RequestParam(required = false) String q,
			@RequestParam(required = false) String type, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer count,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String sort,
			@RequestParam(required = false) String direction, jakarta.servlet.http.HttpServletResponse response) {
		return com.lylac.erp.common.web.ErpPaging.respond(documents.page(q, type, from, to, com.lylac.erp.common.web.ErpPaging.Request.of(page, count, size, sort, direction)), response);
	}

	@GetMapping("/{id}")
	@Transactional(readOnly = true)
	public DocumentView get(@PathVariable Long id) {
		ErpDocument d = documents.get(id);
		return new DocumentView(d.getId(), d.getBranchId(), d.getDocType(), d.getSourceType(), d.getSourceId(),
				d.getNumber(), d.getDocDate(), d.getPartyName(), d.getAmount(), d.getPdfStatus(), d.getPrintCount(),
				d.getIssuedBy(), d.getCreatedAt(), d.getContentHash(), documents.content(d), documents.attachments(id));
	}

	@GetMapping("/{id}/pdf")
	public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
		return pdfResponse(documents.pdf(id), "document-" + id + ".pdf");
	}

	@PostMapping("/{id}/reprint")
	public ResponseEntity<byte[]> reprint(@PathVariable Long id, @RequestParam(defaultValue = "a4") String format) {
		boolean thermal = "thermal".equalsIgnoreCase(format);
		return pdfResponse(documents.reprint(id, thermal), "document-" + id + "-reprint.pdf");
	}

	@GetMapping("/{id}/attachments")
	public List<DocumentService.AttachmentRow> attachments(@PathVariable Long id) {
		return documents.attachments(id);
	}

	@PostMapping("/{id}/attachments")
	public DocumentService.AttachmentRow attach(@PathVariable Long id, @RequestBody AttachmentInput in) {
		byte[] content;
		try {
			content = in.data() == null ? new byte[0] : Base64.getDecoder().decode(in.data());
		} catch (IllegalArgumentException e) {
			throw ErpException.invalid("The file must be sent as base64");
		}
		return documents.attach(id, in.fileName(), content);
	}

	@GetMapping("/{id}/attachments/{attachmentId}")
	@Transactional(readOnly = true)
	public ResponseEntity<byte[]> attachment(@PathVariable Long id, @PathVariable Long attachmentId) {
		DocumentAttachment a = documents.attachment(id, attachmentId);
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(a.getContentType()))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=attachment-" + a.getId())
				.header("X-Content-Type-Options", "nosniff").body(a.getData());
	}

	private static ResponseEntity<byte[]> pdfResponse(byte[] body, String name) {
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
				.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=" + name).body(body);
	}
}
