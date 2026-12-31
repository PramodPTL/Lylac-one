package com.lylac.erp.purchasing.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.catalog.application.ProductDrafts;
import com.lylac.erp.purchasing.infrastructure.PurchaseInvoiceRepository;

/** Tells the catalogue which products are on a draft purchase bill, so their base unit is not renamed silently. */
@Component
public class PurchaseProductDrafts implements ProductDrafts {

	private final PurchaseInvoiceRepository invoices;

	public PurchaseProductDrafts(PurchaseInvoiceRepository invoices) {
		this.invoices = invoices;
	}

	@Override
	@Transactional(readOnly = true)
	public boolean inOpenDraft(Integer businessId, Long productId) {
		return invoices.productInDraft(businessId, productId);
	}
}
