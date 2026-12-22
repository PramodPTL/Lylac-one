package com.lylac.erp.documents.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.documents.domain.DocumentAttachment;

public interface DocumentAttachmentRepository extends JpaRepository<DocumentAttachment, Long> {

	Optional<DocumentAttachment> findByBusinessIdAndDocumentIdAndId(Integer businessId, Long documentId, Long id);

	@Query("select a.id, a.fileName, a.contentType, a.sizeBytes, a.uploadedBy, a.createdAt from DocumentAttachment a "
			+ "where a.businessId = :businessId and a.documentId = :documentId order by a.id")
	List<Object[]> list(Integer businessId, Long documentId);
}
