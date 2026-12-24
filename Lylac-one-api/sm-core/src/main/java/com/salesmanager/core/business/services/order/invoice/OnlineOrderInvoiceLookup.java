package com.salesmanager.core.business.services.order.invoice;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;

/**
 * The tax documents a store's v2 ERP issued for an online order (customer frontend Phase 4, 4.2;
 * decisions D7 and N3): the GST sales invoice raised when the order left the shop, and the credit note raised
 * when an invoiced order was cancelled. The ERP (module lylac-erp) provides the only
 * implementation; without it, or for a store not on the ERP, nothing is offered.
 *
 * <p>Every method takes an order the caller has already loaded and checked (store and customer),
 * never an invoice or document id, so a document cannot be reached by guessing an id. The
 * implementation also checks that the document belongs to that order and to that store.
 */
public interface OnlineOrderInvoiceLookup {

	enum Kind {
		INVOICE, CREDIT_NOTE
	}

	/** One issued document: what it is, its number and the day it was issued. */
	record Issued(Kind kind, String number, LocalDate date) {
	}

	/** One issued document with its PDF as issued (not a reprint). */
	record Pdf(Kind kind, String number, byte[] content) {
	}

	/** True when the store's invoices come from the ERP (its business runs ERP inventory). */
	boolean issuesInvoices(MerchantStore store);

	/** The documents issued for the order, invoice first; empty when none (yet). */
	List<Issued> issued(Order order, MerchantStore store);

	/** The PDF of one document of the order, as issued; empty when there is none. */
	Optional<Pdf> pdf(Order order, MerchantStore store, Kind kind);
}
