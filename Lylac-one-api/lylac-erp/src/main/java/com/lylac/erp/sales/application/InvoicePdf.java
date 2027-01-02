package com.lylac.erp.sales.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.documents.application.DocumentService;

/** The printable invoice (V6.2), on A4 or an 80 mm roll, laid out from {@link SalesDocuments}. */
@Component
public class InvoicePdf {

	private final SalesService sales;
	private final SalesDocuments documents;
	private final DocumentService printer;

	public InvoicePdf(SalesService sales, SalesDocuments documents, DocumentService printer) {
		this.printer = printer;
		this.sales = sales;
		this.documents = documents;
	}

	@Transactional(readOnly = true)
	public byte[] render(Long invoiceId, boolean thermal) {
		return printer.print(documents.invoice(sales.get(invoiceId)), thermal, null);
	}
}
