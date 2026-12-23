package com.lylac.erp.sales.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.documents.application.DocumentService;
import com.lylac.erp.documents.domain.ErpDocument;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesReturn;
import com.lylac.erp.sales.infrastructure.SalesInvoiceRepository;
import com.lylac.erp.sales.infrastructure.SalesReturnRepository;
import com.salesmanager.core.business.services.order.invoice.OnlineOrderInvoiceLookup;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;

/**
 * Lets a customer read the GST invoice, and the credit note of a cancelled invoiced order, of their
 * own online order (customer frontend Phase 4, 4.2; N3 offers both, labelled). The caller has
 * already checked the order's store and customer; here the invoice is found by the store's
 * business and the order id, and must name that order, that branch and the online channel. The
 * PDF is the document as issued, read under a system context for the branch.
 */
@Component
public class OnlineOrderDocuments implements OnlineOrderInvoiceLookup {

	private final OrganisationService organisation;
	private final SalesInvoiceRepository invoices;
	private final SalesReturnRepository returns;
	private final DocumentService documents;

	public OnlineOrderDocuments(OrganisationService organisation, SalesInvoiceRepository invoices,
			SalesReturnRepository returns, DocumentService documents) {
		this.organisation = organisation;
		this.invoices = invoices;
		this.returns = returns;
		this.documents = documents;
	}

	@Override
	@Transactional(readOnly = true)
	public boolean issuesInvoices(MerchantStore store) {
		return branch(store).map(b -> organisation.settings(b.getBusinessId())
				.map(s -> s.isErpInventoryActive()).orElse(false)).orElse(false);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Issued> issued(Order order, MerchantStore store) {
		List<Issued> out = new ArrayList<>();
		Optional<Branch> b = branch(store);
		if (b.isEmpty() || order == null || order.getId() == null) {
			return out;
		}
		Optional<SalesInvoice> invoice = invoiceOf(order, b.get());
		invoice.ifPresent(inv -> {
			out.add(new Issued(Kind.INVOICE, inv.getNumber(), inv.getInvoiceDate()));
			creditNoteOf(inv).ifPresent(r -> out.add(new Issued(Kind.CREDIT_NOTE, r.getNumber(), r.getReturnDate())));
		});
		return out;
	}

	@Override
	@Transactional
	public Optional<Pdf> pdf(Order order, MerchantStore store, Kind kind) {
		Optional<Branch> b = branch(store);
		if (b.isEmpty() || order == null || order.getId() == null || kind == null) {
			return Optional.empty();
		}
		Branch branch = b.get();
		Optional<SalesInvoice> invoice = invoiceOf(order, branch);
		if (invoice.isEmpty()) {
			return Optional.empty();
		}
		SalesInvoice inv = invoice.get();
		return ErpContextHolder.callAs(ErpContext.system(branch.getBusinessId(), branch.getStoreId()), () -> {
			if (kind == Kind.INVOICE) {
				return documents.issued(ErpDocument.SALES_INVOICE, inv.getId(), branch.getStoreId())
						.map(d -> new Pdf(Kind.INVOICE, d.getNumber(), documents.pdf(d.getId())));
			}
			Optional<SalesReturn> note = creditNoteOf(inv);
			if (note.isEmpty()) {
				return Optional.<Pdf>empty();
			}
			return documents.issued(ErpDocument.CREDIT_NOTE, note.get().getId(), branch.getStoreId())
					.map(d -> new Pdf(Kind.CREDIT_NOTE, d.getNumber(), documents.pdf(d.getId())));
		});
	}

	/** The order's online invoice at this branch; one raised elsewhere or for another order is not it. */
	private Optional<SalesInvoice> invoiceOf(Order order, Branch b) {
		return invoices.findByBusinessIdAndOrderId(b.getBusinessId(), order.getId())
				.filter(inv -> order.getId().equals(inv.getOrderId()))
				.filter(inv -> b.getStoreId().equals(inv.getBranchId()))
				.filter(inv -> SalesInvoice.ONLINE.equals(inv.getChannel()));
	}

	/** The credit note raised when the invoiced order was cancelled (not a counter return). */
	private Optional<SalesReturn> creditNoteOf(SalesInvoice inv) {
		return returns.findByBusinessIdAndInvoiceIdOrderByIdDesc(inv.getBusinessId(), inv.getId()).stream()
				.filter(SalesReturn::isStockQuarantinedByOrder)
				.filter(r -> inv.getBranchId().equals(r.getBranchId()))
				.findFirst();
	}

	/** The ERP branch whose page is this store, if the store's business has one. */
	private Optional<Branch> branch(MerchantStore store) {
		if (store == null || store.getId() == null) {
			return Optional.empty();
		}
		Integer business = OrganisationService.businessOf(store).getId();
		return organisation.branches(business).stream().filter(x -> x.getStoreId().equals(store.getId())).findFirst();
	}
}
