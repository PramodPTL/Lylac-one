package com.lylac.erp.sales.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.GstPostingLegs;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.sales.domain.CustomerAccount;
import com.lylac.erp.sales.domain.PosSession;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceCharge;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesReturnCharge;
import com.lylac.erp.sales.domain.SalesPayment;
import com.lylac.erp.sales.domain.SalesReturn;
import com.lylac.erp.sales.domain.SalesReturnLine;
import com.lylac.erp.sales.infrastructure.SalesInvoiceRepository;
import com.lylac.erp.sales.infrastructure.SalesReturnRepository;

/**
 * Sales returns (plan V6.6). The credit note posts at once and the goods go to quarantine; nothing
 * goes back on sale until someone inspects the return and chooses to restock it (baseline 13.5).
 */
@Service
public class SalesReturnService {

	private final com.lylac.erp.purchasing.application.ItcReversalService itc;

	public static final String SOURCE = "SALES_RETURN";

	public record LineInput(Long invoiceLineId, int quantity) {
	}

	/** {@code refundDelivery}: also credit the invoice's delivery charge, with its tax (GST fix plan S4). */
	public record ReturnInput(Long invoiceId, String reason, String refundMethod, Long sessionId, List<LineInput> lines,
			Boolean refundDelivery) {

		public ReturnInput(Long invoiceId, String reason, String refundMethod, Long sessionId, List<LineInput> lines) {
			this(invoiceId, reason, refundMethod, sessionId, lines, null);
		}
	}

	/** {@code openingItc}: the credit taken on written-off units of opening stock, which has no purchase bill. */
	public record Inspection(Long returnLineId, String disposition,
			com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc openingItc) {

		public Inspection(Long returnLineId, String disposition) {
			this(returnLineId, disposition, null);
		}
	}

	private final SalesReturnRepository returns;
	private final SalesInvoiceRepository invoices;
	private final PosSessionService sessions;
	private final CustomerService customers;
	private final InventoryService inventory;
	private final PostingService posting;
	private final NumberingService numbering;
	private final AuditService audit;

	private final SalesDocuments documents;

	public SalesReturnService(SalesReturnRepository returns, SalesInvoiceRepository invoices, PosSessionService sessions,
			CustomerService customers, InventoryService inventory, PostingService posting, NumberingService numbering,
			AuditService audit, SalesDocuments documents, com.lylac.erp.purchasing.application.ItcReversalService itc) {
		this.itc = itc;
		this.documents = documents;
		this.returns = returns;
		this.invoices = invoices;
		this.sessions = sessions;
		this.customers = customers;
		this.inventory = inventory;
		this.posting = posting;
		this.numbering = numbering;
		this.audit = audit;
	}

	/** Takes goods back against an invoice: credit note posted, stock into quarantine, refund by the chosen method. */
	@Transactional
	public SalesReturn create(ReturnInput in) {
		ErpContext c = ErpContextHolder.current();
		SalesInvoice inv = invoices.lock(c.businessId(), in.invoiceId()).filter(i -> i.getBranchId().equals(c.branchId()))
				.orElseThrow(() -> ErpException.notFound("Invoice"));
		if (in.lines() == null || in.lines().isEmpty()) {
			throw ErpException.invalid("Choose what is coming back");
		}
		String method = in.refundMethod() == null ? "" : in.refundMethod().trim().toUpperCase();
		if (!List.of(SalesPayment.CASH, SalesPayment.UPI, SalesPayment.CARD, SalesPayment.CREDIT).contains(method)) {
			throw ErpException.invalid("Refund method must be CASH, UPI, CARD or CREDIT");
		}
		CustomerAccount customer = customers.get(c.businessId(), inv.getCustomerAccountId());
		if (SalesPayment.CREDIT.equals(method) && customer.isWalkIn()) {
			throw ErpException.invalid("A walk-in customer can't be refunded to an account");
		}
		PosSession session = null;
		if (SalesPayment.CASH.equals(method)) {
			if (in.sessionId() == null) {
				throw ErpException.invalid("A cash refund comes out of your open counter session");
			}
			session = sessions.requireOwnOpen(in.sessionId());
		}
		SalesReturn r = new SalesReturn();
		r.setBusinessId(c.businessId());
		r.setBranchId(inv.getBranchId());
		r.setNumber(numbering.next("CN", LocalDate.now()));
		r.setInvoiceId(inv.getId());
		// a credit note goes out under the invoice's registration and GSTIN (GST fix plan phase 3)
		r.setRegistrationId(inv.getRegistrationId());
		r.setOwnGstin(inv.getOwnGstin());
		r.setCustomerAccountId(customer.getId());
		r.setReturnDate(LocalDate.now());
		r.setReason(in.reason() == null || in.reason().isBlank() ? "Customer return" : in.reason().trim());
		r.setRefundMethod(method);
		r.setPosSessionId(session == null ? null : session.getId());
		Map<Long, SalesInvoiceLine> byId = new HashMap<>();
		inv.getLines().forEach(l -> byId.put(l.getId(), l));
		Map<Long, Integer> asked = new HashMap<>();
		for (LineInput li : in.lines()) {
			SalesInvoiceLine line = byId.get(li.invoiceLineId());
			if (line == null) {
				throw ErpException.invalid("That line is not on invoice " + inv.getNumber());
			}
			int already = asked.merge(line.getId(), li.quantity(), Integer::sum) - li.quantity();
			if (li.quantity() <= 0 || line.getReturnedQuantity() + already + li.quantity() > line.getQuantity()) {
				throw ErpException.conflict("RETURN_TOO_MANY", "Only " + (line.getQuantity() - line.getReturnedQuantity() - already)
						+ " of " + line.getProductName() + " can come back");
			}
		}
		r = returns.saveAndFlush(r);
		for (LineInput li : in.lines()) {
			SalesInvoiceLine line = byId.get(li.invoiceLineId());
			r.addLine(returnLine(c.businessId(), line, li.quantity()));
			inventory.change(line.getBatchId(), MovementType.CUSTOMER_RETURN, 0, li.quantity(), SOURCE, r.getId(),
					"sales-return:" + r.getId() + ":" + line.getId() + ":" + line.getReturnedQuantity(), r.getReason());
			line.setReturnedQuantity(line.getReturnedQuantity() + li.quantity());
		}
		if (Boolean.TRUE.equals(in.refundDelivery())) {
			if (refundCharges(r, inv) == 0) {
				throw ErpException.conflict("NO_DELIVERY_TO_REFUND", "Invoice " + inv.getNumber()
						+ " has no delivery charge left to refund");
			}
		}
		finish(r, inv, customer);
		audit.record("SalesReturn", r.getId(), "CREATE", null,
				Map.of("number", r.getNumber(), "invoice", inv.getNumber(), "total", r.getTotal(), "refund", method));
		return r;
	}

	/**
	 * A dispatched online order was cancelled: the order flow has already put its stock into quarantine,
	 * so this raises the credit note for whatever of the invoice is still not returned. Idempotent.
	 */
	@Transactional
	public void cancelOrder(Integer businessId, Integer branchId, Long orderId) {
		ErpContextHolder.callAs(ErpContext.system(businessId, branchId), () -> {
			SalesInvoice inv = invoices.findByBusinessIdAndOrderId(businessId, orderId).orElse(null);
			if (inv == null || returns.existsByBusinessIdAndInvoiceIdAndStockQuarantinedByOrderTrue(businessId, inv.getId())) {
				return null;
			}
			inv = invoices.lock(businessId, inv.getId()).orElseThrow();
			CustomerAccount customer = customers.get(businessId, inv.getCustomerAccountId());
			SalesReturn r = new SalesReturn();
			r.setBusinessId(businessId);
			r.setBranchId(inv.getBranchId());
			r.setNumber(numbering.next(businessId, inv.getBranchId(), "CN", LocalDate.now()));
			r.setInvoiceId(inv.getId());
			r.setRegistrationId(inv.getRegistrationId());
			r.setOwnGstin(inv.getOwnGstin());
			r.setCustomerAccountId(customer.getId());
			r.setReturnDate(LocalDate.now());
			r.setReason("Online order cancelled after dispatch");
			r.setRefundMethod(SalesPayment.CREDIT);
			r.setStockQuarantinedByOrder(true);
			r = returns.saveAndFlush(r);
			for (SalesInvoiceLine line : inv.getLines()) {
				int left = line.getQuantity() - line.getReturnedQuantity();
				if (left > 0) {
					r.addLine(returnLine(businessId, line, left));
					line.setReturnedQuantity(line.getQuantity());
				}
			}
			// the whole invoice is undone, so its delivery charge is credited too
			refundCharges(r, inv);
			if (r.getLines().isEmpty() && r.getCharges().isEmpty()) {
				returns.delete(r);
				return null;
			}
			finish(r, inv, customer);
			audit.record("SalesReturn", r.getId(), "ORDER_CANCELLED", null, Map.of("order", orderId, "total", r.getTotal()));
			return null;
		});
	}

	/**
	 * Decides what happens to returned goods (V6.6): RESTOCK puts sellable units back on sale, WRITE_OFF
	 * removes them, QUARANTINE keeps them aside. Only an explicit RESTOCK ever makes returned stock sellable.
	 */
	@Transactional
	public SalesReturn inspect(Long returnId, List<Inspection> decisions) {
		ErpContext c = ErpContextHolder.current();
		SalesReturn r = returns.lock(c.businessId(), returnId).filter(x -> x.getBranchId().equals(c.branchId()))
				.orElseThrow(() -> ErpException.notFound("Return"));
		if (!SalesReturn.PENDING_INSPECTION.equals(r.getStatus())) {
			throw ErpException.conflict("ALREADY_INSPECTED", "Return " + r.getNumber() + " is already inspected");
		}
		Map<Long, String> chosen = new HashMap<>();
		Map<Long, com.lylac.erp.purchasing.application.ItcReversalService.OpeningItc> opening = new HashMap<>();
		for (Inspection d : decisions == null ? List.<Inspection>of() : decisions) {
			String disp = d.disposition() == null ? "" : d.disposition().trim().toUpperCase();
			if (!List.of(SalesReturnLine.RESTOCK, SalesReturnLine.QUARANTINE, SalesReturnLine.WRITE_OFF).contains(disp)) {
				throw ErpException.invalid("Choose RESTOCK, QUARANTINE or WRITE_OFF for each line");
			}
			chosen.put(d.returnLineId(), disp);
			if (d.openingItc() != null) {
				opening.put(d.returnLineId(), d.openingItc());
			}
		}
		LocalDate today = LocalDate.now();
		for (SalesReturnLine l : r.getLines()) {
			String disp = chosen.get(l.getId());
			if (disp == null) {
				throw ErpException.invalid("Choose what happens to every returned line");
			}
			String key = "return-inspect:" + l.getId();
			switch (disp) {
			case SalesReturnLine.RESTOCK -> {
				InventoryBatch b = inventory.requireBatch(c.businessId(), l.getBatchId());
				if (!b.isSellableOn(today)) {
					throw ErpException.conflict("NOT_SELLABLE", "Batch " + b.getBatchNo()
							+ " is expired or blocked; write it off or keep it in quarantine");
				}
				inventory.change(l.getBatchId(), MovementType.RESTOCK, l.getQuantity(), -l.getQuantity(), SOURCE, r.getId(),
						key, "Inspected and restocked");
			}
			case SalesReturnLine.WRITE_OFF -> {
				inventory.change(l.getBatchId(), MovementType.WRITE_OFF, 0, -l.getQuantity(), SOURCE, r.getId(), key,
						"Returned goods written off");
				// GST fix plan E1: goods that will never be sold give back their input tax credit
				itc.reverse(c.businessId(), r.getBranchId(), l.getBatchId(), l.getQuantity(),
						com.lylac.erp.purchasing.application.ItcReversalService.WRITTEN_OFF, SOURCE, r.getId(), key,
						opening.get(l.getId()), today);
			}
			default -> {
				// stays in quarantine
			}
			}
			l.setDisposition(disp);
		}
		r.setStatus(SalesReturn.INSPECTED);
		r.setInspectedBy(c.userId());
		r.setInspectedAt(Instant.now());
		audit.record("SalesReturn", r.getId(), "INSPECT", null, Map.of("decisions", chosen.toString()));
		return r;
	}

	@Transactional(readOnly = true)
	public SalesReturn get(Long id) {
		ErpContext c = ErpContextHolder.current();
		SalesReturn r = returns.findByBusinessIdAndId(c.businessId(), id).filter(x -> c.canActIn(x.getBranchId()))
				.orElseThrow(() -> ErpException.notFound("Return"));
		r.getLines().size();
		return r;
	}

	/** Sort keys of the returns list (ADR 0050); the default is the newest first. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts SORTS = com.lylac.erp.common.web.ErpPaging.Sorts
			.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id").and("date", "returnDate")
			.and("number", "number");

	/** One page of the branch's returns (100 a page by default), with their lines read. */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<SalesReturn> page(String status,
			com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		org.springframework.data.domain.Page<SalesReturn> out = returns.page(c.businessId(), c.branchId(),
				status == null || status.isBlank() ? null : status.trim(),
				com.lylac.erp.common.web.ErpPaging.pageable(request, 100, SORTS));
		out.forEach(r -> r.getLines().size());
		return out;
	}

	@Transactional(readOnly = true)
	public List<SalesReturn> list(String status) {
		ErpContext c = ErpContextHolder.current();
		List<SalesReturn> out = returns.list(c.businessId(), c.branchId(), status, PageRequest.of(0, 100));
		out.forEach(r -> r.getLines().size());
		return out;
	}

	/**
	 * The invoice lines the returns came from, by line id, in one query: a return line names its quantity in the unit
	 * the customer bought (units plan, phase 4).
	 */
	@Transactional(readOnly = true)
	public Map<Long, SalesInvoiceLine> invoiceLinesOf(List<SalesReturn> rs) {
		ErpContext c = ErpContextHolder.current();
		List<Long> ids = rs.stream().map(SalesReturn::getInvoiceId).distinct().toList();
		Map<Long, SalesInvoiceLine> out = new HashMap<>();
		if (!ids.isEmpty()) {
			invoices.findByBusinessIdAndIdIn(c.businessId(), ids).forEach(i -> i.getLines().forEach(l -> out.put(l.getId(), l)));
		}
		return out;
	}

	// ---------------------------------------------------------------- helpers

	/** The returned share of a line, worked out so that returning every unit gives back exactly the line's values. */
	private static SalesReturnLine returnLine(Integer businessId, SalesInvoiceLine line, int quantity) {
		int n = line.getQuantity();
		int from = line.getReturnedQuantity();
		int to = from + quantity;
		TaxSnapshot t = line.getTax();
		TaxSnapshot share = new TaxSnapshot(t.getHsnCode(), part(t.getTaxableValue(), from, to, n), t.getRate(),
				part(t.getCgst(), from, to, n), part(t.getSgst(), from, to, n), part(t.getIgst(), from, to, n),
				part(t.getCess(), from, to, n), t.getCategory());
		SalesReturnLine r = new SalesReturnLine();
		r.setBusinessId(businessId);
		r.setInvoiceLineId(line.getId());
		r.setProductId(line.getProductId());
		r.setBatchId(line.getBatchId());
		r.setQuantity(quantity);
		r.setTax(share);
		r.setCostValue(part(line.getCostValue(), from, to, n));
		return r;
	}

	static BigDecimal part(BigDecimal v, int from, int to, int n) {
		BigDecimal value = v == null ? BigDecimal.ZERO : v;
		BigDecimal upTo = value.multiply(BigDecimal.valueOf(to)).divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
		BigDecimal before = value.multiply(BigDecimal.valueOf(from)).divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
		return upTo.subtract(before);
	}

	/** Credits every charge of the invoice not refunded yet, each with the tax it carried; returns how many. */
	private int refundCharges(SalesReturn r, SalesInvoice inv) {
		int n = 0;
		for (SalesInvoiceCharge ch : inv.getCharges()) {
			if (ch.isRefunded()) {
				continue;
			}
			SalesReturnCharge rc = new SalesReturnCharge();
			rc.setBusinessId(r.getBusinessId());
			rc.setInvoiceChargeId(ch.getId());
			rc.setAmount(ch.getAmount());
			rc.setTax(ch.getTax().copy());
			r.addCharge(rc);
			ch.setRefunded(true);
			n++;
		}
		return n;
	}

	/** Totals the return and posts the credit note: sales returns and output GST reduced, refund owed or paid. */
	private void finish(SalesReturn r, SalesInvoice inv, CustomerAccount customer) {
		BigDecimal taxable = BigDecimal.ZERO, total = BigDecimal.ZERO;
		List<TaxSnapshot> taxes = new ArrayList<>();
		for (SalesReturnLine l : r.getLines()) {
			taxable = taxable.add(l.getTax().getTaxableValue());
			total = total.add(l.getTax().total());
			taxes.add(l.getTax());
		}
		for (SalesReturnCharge ch : r.getCharges()) {
			taxable = taxable.add(ch.getTax().getTaxableValue());
			total = total.add(ch.getTax().total());
			taxes.add(ch.getTax());
		}
		r.setTotal(total);
		String text = "Credit note " + r.getNumber() + " against " + inv.getNumber() + " (" + customer.getName() + ")";
		List<Leg> legs = new ArrayList<>();
		legs.add(Leg.debit(PostingRoles.SALES_RETURNS, taxable, text));
		for (Leg out : GstPostingLegs.output(taxes, text)) {
			legs.add(Leg.debit(out.role(), out.credit(), text));
		}
		legs.add(switch (r.getRefundMethod()) {
		case SalesPayment.CASH -> Leg.credit(PostingRoles.CASH, total, text + " (cash refund)");
		case SalesPayment.UPI, SalesPayment.CARD -> Leg.credit(PostingRoles.CARD_UPI_CLEARING, total,
				text + " (" + r.getRefundMethod().toLowerCase() + " refund)");
		default -> new Leg(PostingRoles.RECEIVABLE, null, BigDecimal.ZERO, total, CustomerService.PARTY, customer.getId(),
				text);
		});
		r.setJournalEntryId(posting.post(new Posting(r.getBranchId(), r.getReturnDate(), SOURCE, r.getId(),
				"sales-return:" + r.getId(), text, legs)).getId());
		documents.issueCreditNote(r, inv);
	}
}
