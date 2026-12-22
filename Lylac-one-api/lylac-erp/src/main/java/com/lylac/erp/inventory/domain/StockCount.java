package com.lylac.erp.inventory.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A physical stock count of one branch (plan V2.9, V2.10). Posting turns each line's variance into an
 * adjustment movement. A variance over the business's limit waits for someone with inventory.approve.
 */
@Entity
@Table(name = "erp_stock_count", schema = "lylac_erp")
public class StockCount extends BranchScopedEntity {

	public static final String DRAFT = "DRAFT";
	public static final String PENDING_APPROVAL = "PENDING_APPROVAL";
	public static final String POSTED = "POSTED";
	public static final String CANCELLED = "CANCELLED";

	@Column(name = "number", nullable = false, length = 40)
	private String number;

	@Column(name = "status", nullable = false, length = 20)
	private String status = DRAFT;

	@Column(name = "reason", length = 200)
	private String reason;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "posted_by")
	private Long postedBy;

	@Column(name = "posted_at")
	private Instant postedAt;

	@OneToMany(mappedBy = "count", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	@OrderBy("id")
	private List<StockCountLine> lines = new ArrayList<>();

	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public Long getCreatedBy() { return createdBy; }
	public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
	public Long getPostedBy() { return postedBy; }
	public Instant getPostedAt() { return postedAt; }
	public List<StockCountLine> getLines() { return lines; }

	public void posted(Long by) {
		status = POSTED;
		postedBy = by;
		postedAt = Instant.now();
	}

	public StockCountLine addLine(Long productId, Long batchId, int systemQuantity) {
		StockCountLine l = new StockCountLine();
		l.setCount(this);
		l.setProductId(productId);
		l.setBatchId(batchId);
		l.setSystemQuantity(systemQuantity);
		lines.add(l);
		return l;
	}
}
