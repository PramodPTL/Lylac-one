package com.lylac.erp.sales.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.documents.application.DocumentPdf;

/** The printable invoice (V6.2), on A4 or an 80 mm roll, laid out from {@link SalesDocuments}. */
@Component
public class InvoicePdf {

	private final SalesService sales;
	private final SalesDocuments documents;

	public InvoicePdf(SalesService sales, SalesDocuments documents) {
		this.sales = sales;
		this.documents = documents;
	}

	@Transactional(readOnly = true)
	public byte[] render(Long invoiceId, boolean thermal) {
		return DocumentPdf.render(documents.invoice(sales.get(invoiceId)), thermal, null);
	}
}
