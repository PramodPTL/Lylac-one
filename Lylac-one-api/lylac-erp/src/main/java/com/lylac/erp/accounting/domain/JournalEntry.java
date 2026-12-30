package com.lylac.erp.accounting.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A posted journal entry (plan V3.3). Entries are posted when saved and never edited: a mistake is
 * put right by a reversal entry. The database refuses an unbalanced entry and any change other than
 * marking it reversed.
 */
@Entity
@Table(name = "erp_journal_entry", schema = "lylac_erp")
public class JournalEntry extends BusinessScopedEntity {

	public static final String POSTED = "POSTED";
	public static final String REVERSED = "REVERSED";

	@Column(name = "book_id", nullable = false, updatable = false)
	private Long bookId;

	@Column(name = "branch_id", nullable = false, updatable = false)
	private Integer branchId;

	@Column(name = "period_id", nullable = false, updatable = false)
	private Long periodId;

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "entry_date", nullable = false, updatable = false)
	private LocalDate entryDate;

	/** What created it: MANUAL, INVENTORY_MOVEMENT, PURCHASE_INVOICE, SALES_INVOICE, ... */
	@Column(name = "source_type", nullable = false, length = 40, updatable = false)
	private String sourceType;

	@Column(name = "source_id", updatable = false)
	private Long sourceId;

	/** Makes posting idempotent: one entry per source document and purpose (V3.5). */
	@Column(name = "source_key", length = 120, updatable = false)
	private String sourceKey;

	@Column(name = "narration", length = 300, updatable = false)
	private String narration;

	@Column(name = "total", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal total;

	@Column(name = "status", nullable = false, length = 10)
	private String status = POSTED;

	@Column(name = "reversal_of_id", updatable = false)
	private Long reversalOfId;

	@Column(name = "reversed_by_id")
	private Long reversedById;

	@Column(name = "posted_by", updatable = false)
	private Long postedBy;

	/** The GST registration the entry was posted under (ADR 0053); never changes once posted. */
	@Column(name = "registration_id", updatable = false)
	private Long registrationId;

	@OneToMany(mappedBy = "entry", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
	@OrderBy("lineNo")
	private List<JournalLine> lines = new ArrayList<>();

	public void addLine(JournalLine line) {
		line.setEntry(this);
		line.setLineNo(lines.size() + 1);
		lines.add(line);
	}

	public Long getBookId() { return bookId; }
	public void setBookId(Long bookId) { this.bookId = bookId; }
	public Integer getBranchId() { return branchId; }
	public void setBranchId(Integer branchId) { this.branchId = branchId; }
	public Long getPeriodId() { return periodId; }
	public void setPeriodId(Long periodId) { this.periodId = periodId; }
	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public LocalDate getEntryDate() { return entryDate; }
	public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
	public String getSourceType() { return sourceType; }
	public void setSourceType(String sourceType) { this.sourceType = sourceType; }
	public Long getSourceId() { return sourceId; }
	public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
	public String getSourceKey() { return sourceKey; }
	public void setSourceKey(String sourceKey) { this.sourceKey = sourceKey; }
	public String getNarration() { return narration; }
	public void setNarration(String narration) { this.narration = narration; }
	public BigDecimal getTotal() { return total; }
	public void setTotal(BigDecimal total) { this.total = total; }
	public String getStatus() { return status; }
	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public Long getReversalOfId() { return reversalOfId; }
	public void setReversalOfId(Long reversalOfId) { this.reversalOfId = reversalOfId; }
	public Long getReversedById() { return reversedById; }
	public Long getPostedBy() { return postedBy; }
	public void setPostedBy(Long postedBy) { this.postedBy = postedBy; }
	public List<JournalLine> getLines() { return lines; }

	public void markReversed(Long reversalId) {
		if (!POSTED.equals(status)) {
			throw new IllegalStateException("Entry " + number + " is already reversed");
		}
		status = REVERSED;
		reversedById = reversalId;
	}
}
