package com.lylac.erp.purchasing.infrastructure;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.purchasing.domain.GoodsReceipt;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, Long> {

	List<GoodsReceipt> findByBusinessIdAndInvoiceId(Integer businessId, Long invoiceId);
}
