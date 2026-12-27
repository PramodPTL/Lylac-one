package com.lylac.erp.documents.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.documents.domain.ErpDocument;

public interface ErpDocumentRepository extends JpaRepository<ErpDocument, Long> {

	Optional<ErpDocument> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<ErpDocument> findByBusinessIdAndDocTypeAndSourceId(Integer businessId, String docType, Long sourceId);

	@Query("select new com.lylac.erp.documents.infrastructure.DocumentRow(d.id, d.branchId, d.docType, d.sourceType, "
			+ "d.sourceId, d.number, d.docDate, d.partyName, d.amount, d.pdfStatus, d.printCount, d.createdAt) "
			+ "from ErpDocument d where d.businessId = :businessId and d.branchId = :branchId "
			+ "and (:docType = '' or d.docType = :docType) and d.docDate between :from and :to "
			+ "and (lower(d.number) like :pattern or lower(coalesce(d.partyName, '')) like :pattern) "
			+ "order by d.docDate desc, d.id desc")
	List<DocumentRow> search(Integer businessId, Integer branchId, String docType, LocalDate from, LocalDate to,
			String pattern, Pageable page);

	/** One page of the branch's documents; the order comes from {@code page} (ADR 0050). */
	@Query(value = "select new com.lylac.erp.documents.infrastructure.DocumentRow(d.id, d.branchId, d.docType, d.sourceType, "
			+ "d.sourceId, d.number, d.docDate, d.partyName, d.amount, d.pdfStatus, d.printCount, d.createdAt) "
			+ "from ErpDocument d where d.businessId = :businessId and d.branchId = :branchId "
			+ "and (:docType = '' or d.docType = :docType) and d.docDate between :from and :to "
			+ "and (lower(d.number) like :pattern or lower(coalesce(d.partyName, '')) like :pattern)",
			countQuery = "select count(d) from ErpDocument d where d.businessId = :businessId and d.branchId = :branchId "
			+ "and (:docType = '' or d.docType = :docType) and d.docDate between :from and :to "
			+ "and (lower(d.number) like :pattern or lower(coalesce(d.partyName, '')) like :pattern)")
	org.springframework.data.domain.Page<DocumentRow> page(Integer businessId, Integer branchId, String docType,
			LocalDate from, LocalDate to, String pattern, Pageable page);
}
