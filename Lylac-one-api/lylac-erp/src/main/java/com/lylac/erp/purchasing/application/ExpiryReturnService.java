package com.lylac.erp.purchasing.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
import com.lylac.erp.gst.application.GstService;
import com.lylac.erp.inventory.application.InventoryService;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.InventoryMovement;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.purchasing.domain.ExpiryReturn;
import com.lylac.erp.purchasing.domain.ExpiryReturnLine;
import com.lylac.erp.purchasing.domain.Supplier;
import com.lylac.erp.purchasing.infrastructure.ExpiryReturnRepository;

/**
 * Expired stock returned to a supplier (plan V8.2). It is written off at cost when it leaves (the
 * supplier may refuse it), and the supplier's credit note, when it comes, reduces what is owed to the
 * supplier and recovers the loss and, for a regular-scheme business, reverses the input tax credited.
 */
@Service
public class ExpiryReturnService {

	private final ItcReversalService itc;

	public record LineInput(Long batchId, int quantity) {
	}

	public record ReturnInput(Long supplierId, String note, List<LineInput> lines) {
	}

	public record CreditInput(String creditNoteNo, LocalDate date, BigDecimal taxable, BigDecimal tax) {
	}

	private final ExpiryReturnRepository returns;
	private final SupplierService suppliers;
	private final InventoryService inventory;
	private final GstService gst;
	private final PostingService posting;
	private final NumberingService numbering;
	private final OrganisationService organisation;
	private final AuditService audit;

	public ExpiryReturnService(ExpiryReturnRepository returns, SupplierService suppliers, InventoryService inventory,
			GstService gst, PostingService posting, NumberingService numbering, OrganisationService organisation,
			AuditService audit, ItcReversalService itc) {
		this.itc = itc;
		this.returns = returns;
		this.suppliers = suppliers;
		this.inventory = inventory;
		this.gst = gst;
		this.posting = posting;
		this.numbering = numbering;
		this.organisation = organisation;
		this.audit = audit;
	}

	/** Sends expired units back: stock leaves the batches and their cost is written off until the supplier credits it. */
	@Transactional
	public ExpiryReturn send(ReturnInput in) {
		ErpContext c = ErpContextHolder.current();
		Supplier supplier = suppliers.get(c.businessId(), in.supplierId());
		if (in.lines() == null || in.lines().isEmpty()) {
			throw ErpException.invalid("Choose the expired batches going back");
		}
		LocalDate today = LocalDate.now();
		ExpiryReturn r = new ExpiryReturn();
		r.setBusinessId(c.businessId());
		r.setBranchId(c.branchId());
		r.setNumber(numbering.next("XR", today));
		r.setSupplierId(supplier.getId());
		r.setReturnDate(today);
		var registration = organisation.branchRegistration(c.businessId(), c.branchId()).orElse(null);
		if (registration != null) {
			r.setRegistrationId(registration.getId());
			r.setOwnGstin(registration.getGstin());
		}
		r.setNote(in.note() == null || in.note().isBlank() ? null : in.note().trim());
		r = returns.saveAndFlush(r);
		BigDecimal total = BigDecimal.ZERO;
		BigDecimal carried = BigDecimal.ZERO;
		Set<Long> seen = new HashSet<>();
		for (LineInput li : in.lines()) {
			InventoryBatch b = inventory.requireBatch(c.businessId(), li.batchId());
			if (!b.getBranchId().equals(c.branchId())) {
				throw ErpException.notFound("Batch");
			}
			if (!seen.add(b.getId())) {
				throw ErpException.invalid("Batch " + b.getBatchNo() + " is listed twice");
			}
			if (!b.isExpiredOn(today.plusDays(1))) {
				throw ErpException.conflict("NOT_EXPIRED", "Batch " + b.getBatchNo() + " has not expired");
			}
			if (li.quantity() <= 0) {
				throw ErpException.invalid("Quantities must be more than 0");
			}
			int[] split = inventory.heldSplit(c.businessId(), b.getId(), li.quantity());
			BigDecimal cost = b.getPurchaseCost() == null ? BigDecimal.ZERO : b.getPurchaseCost();
			BigDecimal value = cost.multiply(BigDecimal.valueOf(li.quantity())).setScale(2, RoundingMode.HALF_UP);
			ExpiryReturnLine line = new ExpiryReturnLine();
			line.setBusinessId(c.businessId());
			line.setProductId(b.getProductId());
			line.setBatchId(b.getId());
			line.setBatchNo(b.getBatchNo());
			line.setQuantity(li.quantity());
			line.setUnitCost(cost);
			line.setCostValue(value);
			r.addLine(line);
			InventoryMovement moved = inventory.change(b.getId(), MovementType.PURCHASE_RETURN, -split[0], -split[1],
					"EXPIRY_RETURN", r.getId(), "expiry-return:" + r.getId() + ":" + b.getId(),
					"Expired, returned to " + supplier.getName());
			total = total.add(value);
			carried = carried.add(moved.getValueChange().negate());
		}
		r.setCostValue(total);
		if (carried.signum() > 0) {
			String text = "Expired stock returned to " + supplier.getName() + " (" + r.getNumber() + ")";
			r.setJournalEntryId(posting.post(new Posting(null, today, "EXPIRY_RETURN", r.getId(), "expiry-return:" + r.getId(),
					text, List.of(Leg.debit(PostingRoles.STOCK_WRITE_OFF, carried, text), Leg.credit(PostingRoles.STOCK, carried, text))))
					.getId());
		}
		audit.record("ExpiryReturn", r.getId(), "SEND", null, Map.of("number", r.getNumber(), "cost", total));
		return r;
	}

	/** The supplier's credit note for the return: the payable falls, the loss and any input tax claimed are reversed. */
	@Transactional
	public ExpiryReturn credit(Long id, CreditInput in) {
		ErpContext c = ErpContextHolder.current();
		ExpiryReturn r = lock(c, id);
		if (!ExpiryReturn.SENT.equals(r.getStatus())) {
			throw ErpException.conflict("NOT_SENT", "Return " + r.getNumber() + " is already settled");
		}
		if (in.creditNoteNo() == null || in.creditNoteNo().isBlank()) {
			throw ErpException.invalid("Enter the supplier's credit note number");
		}
		BigDecimal taxable = PostingService.money(in.taxable() == null ? BigDecimal.ZERO : in.taxable());
		BigDecimal tax = PostingService.money(in.tax() == null ? BigDecimal.ZERO : in.tax());
		if (taxable.signum() <= 0 || tax.signum() < 0) {
			throw ErpException.invalid("The credit note's value must be more than 0");
		}
		Supplier supplier = suppliers.get(c.businessId(), r.getSupplierId());
		BusinessSettings s = organisation.requireSettings(c.businessId());
		boolean claims = s.getGstScheme() == GstScheme.REGULAR && supplier.getGstin() != null;
		LocalDate day = in.date() == null ? LocalDate.now() : in.date();
		String text = "Credit note " + in.creditNoteNo().trim() + " from " + supplier.getName() + " for " + r.getNumber();
		BigDecimal total = taxable.add(tax);
		List<Leg> legs = new ArrayList<>();
		legs.add(new Leg(PostingRoles.PAYABLE, null, total, BigDecimal.ZERO, SupplierService.PARTY, supplier.getId(), text));
		legs.add(Leg.credit(PostingRoles.STOCK_WRITE_OFF, claims ? taxable : total, text));
		if (claims && tax.signum() > 0) {
			String branchState = gst.branchState(c.businessId(), r.getBranchId(), s);
			if (supplier.getStateCode() == null || supplier.getStateCode().equals(branchState)) {
				BigDecimal half = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
				legs.add(Leg.credit(PostingRoles.INPUT_CGST, half, text));
				legs.add(Leg.credit(PostingRoles.INPUT_SGST, tax.subtract(half), text));
			} else {
				legs.add(Leg.credit(PostingRoles.INPUT_IGST, tax, text));
			}
		}
		r.setCreditNoteNo(in.creditNoteNo().trim());
		r.setCreditDate(day);
		r.setCreditTaxable(taxable);
		r.setCreditTax(tax);
		r.setCreditEntryId(posting.post(new Posting(r.getBranchId(), day, "EXPIRY_CREDIT", r.getId(), "expiry-credit:" + r.getId(),
				text, legs)).getId());
		r.setStatus(ExpiryReturn.CREDITED);
		audit.record("ExpiryReturn", r.getId(), "CREDIT", null, Map.of("creditNote", r.getCreditNoteNo(), "total", total));
		return r;
	}

	/** The supplier refused the goods: the write-off stands. */
	@Transactional
	public ExpiryReturn reject(Long id) {
		return reject(id, Map.of());
	}

	/**
	 * The supplier refused the goods: the write-off stands, and the input tax credit of the returned units goes back
	 * (GST fix plan E2). {@code openingItc} gives, by batch, the credit taken on units of opening stock.
	 */
	@Transactional
	public ExpiryReturn reject(Long id, Map<Long, ItcReversalService.OpeningItc> openingItc) {
		ErpContext c = ErpContextHolder.current();
		ExpiryReturn r = lock(c, id);
		if (!ExpiryReturn.SENT.equals(r.getStatus())) {
			throw ErpException.conflict("NOT_SENT", "Return " + r.getNumber() + " is already settled");
		}
		for (var line : r.getLines()) {
			itc.reverse(c.businessId(), r.getBranchId(), line.getBatchId(), line.getQuantity(),
					ItcReversalService.EXPIRY_RETURN_REFUSED, "EXPIRY_RETURN", r.getId(),
					"expiry-refused:" + r.getId() + ":" + line.getBatchId(),
					openingItc == null ? null : openingItc.get(line.getBatchId()), LocalDate.now());
		}
		r.setStatus(ExpiryReturn.REJECTED);
		audit.record("ExpiryReturn", r.getId(), "REJECTED", null, Map.of("number", r.getNumber()));
		return r;
	}

	/** One page of the branch's expiry returns, newest first by default (100 a page), with their lines read. */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<ExpiryReturn> page(com.lylac.erp.common.web.ErpPaging.Request request) {
		ErpContext c = ErpContextHolder.current();
		org.springframework.data.domain.Page<ExpiryReturn> out = returns.page(c.businessId(), c.branchId(), com.lylac.erp.common.web.ErpPaging.pageable(request, 100,
				com.lylac.erp.common.web.ErpPaging.Sorts.by("id", org.springframework.data.domain.Sort.Direction.DESC, "id")));
		out.forEach(x -> x.getLines().size());
		return out;
	}

	@Transactional(readOnly = true)
	public List<ExpiryReturn> list() {
		ErpContext c = ErpContextHolder.current();
		List<ExpiryReturn> out = returns.list(c.businessId(), c.branchId(), PageRequest.of(0, 100));
		out.forEach(x -> x.getLines().size());
		return out;
	}

	private ExpiryReturn lock(ErpContext c, Long id) {
		ExpiryReturn r = returns.lock(c.businessId(), id).filter(x -> x.getBranchId().equals(c.branchId()))
				.orElseThrow(() -> ErpException.notFound("Expiry return"));
		r.getLines().size();
		return r;
	}
}
