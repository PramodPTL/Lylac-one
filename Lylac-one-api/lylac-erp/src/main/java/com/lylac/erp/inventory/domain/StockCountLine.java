package com.lylac.erp.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One batch on a stock count: what the system held when the count started and what was counted. */
@Entity
@Table(name = "erp_stock_count_line", schema = "lylac_erp")
public class StockCountLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "count_id", nullable = false)
	private StockCount count;

	@Column(name = "product_id", nullable = false)
	private Long productId;

	@Column(name = "batch_id", nullable = false)
	private Long batchId;

	@Column(name = "system_quantity", nullable = false)
	private int systemQuantity;

	@Column(name = "counted_quantity")
	private Integer countedQuantity;

	public Long getId() { return id; }
	public StockCount getCount() { return count; }
	public void setCount(StockCount count) { this.count = count; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public int getSystemQuantity() { return systemQuantity; }
	public void setSystemQuantity(int v) { this.systemQuantity = v; }
	public Integer getCountedQuantity() { return countedQuantity; }
	public void setCountedQuantity(Integer v) { this.countedQuantity = v; }

	public int variance() {
		return countedQuantity == null ? 0 : countedQuantity - systemQuantity;
	}
}
