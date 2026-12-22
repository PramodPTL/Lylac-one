package com.lylac.erp.documents.infrastructure;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A document in a list, without its content or PDF. */
public record DocumentRow(Long id, Integer branchId, String docType, String sourceType, Long sourceId, String number,
		LocalDate docDate, String partyName, BigDecimal amount, String pdfStatus, int printCount, Instant createdAt) {
}
