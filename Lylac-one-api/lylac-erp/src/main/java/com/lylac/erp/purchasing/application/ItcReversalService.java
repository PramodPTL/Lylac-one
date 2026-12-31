package com.lylac.erp.purchasing.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.purchasing.domain.ItcReversal;
import com.lylac.erp.purchasing.domain.PurchaseInvoiceLine;
import com.lylac.erp.purchasing.infrastructure.ItcReversalRepository;
import com.lylac.erp.purchasing.infrastructure.PurchaseInvoiceRepository;

/**
 * Reverses the input tax credit of stock that leaves without being sold (GST fix plan E1, E2): expired, damaged,
 * lost or stolen stock, returned goods written off, and expiry returns the supplier refused. The credit comes from
 * the purchase lines that brought the batch in, in proportion to the units (10 of 100 units reverse 10% of the
 * line's credit); for opening stock, which has no purchase bill, the user gives the credit instead of it being
 * guessed. Each source is reversed once: a repeated action finds the reversal already made.
 */
@Service
public class ItcReversalService {

	public static final String EXPIRED = "EXPIRED";
	public static final String DAMAGED = "DAMAGED";
	public static final String LOST = "LOST";
	public static final String STOLEN = "STOLEN";
	public static final String WRITTEN_OFF = "WRITTEN_OFF";
	public static final String EXPIRY_RETURN_REFUSED = "EXPIRY_RETURN_REFUSED";

	public static final String SOURCE = "ITC_REVERSAL";

	/** Credit the user gives for units of opening stock, by tax head. */
	public record OpeningItc(BigDecimal cgst, BigDecimal sgst, BigDecimal igst) {
		BigDecimal total() {
			return money(cgst).add(money(sgst)).add(money(igst));
		}
	}

	private final ItcReversalRepository reversals;
	private final PurchaseInvoiceRepository invoices;
	private final PostingService posting;
	private final OrganisationService organisation;
	private final AuditService audit;

	public ItcReversalService(ItcReversalRepository reversals, PurchaseInvoiceRepository invoices, PostingService posting,
			OrganisationService organisation, AuditService audit) {
		this.reversals = reversals;
		this.invoices = invoices;
		this.posting = posting;
		this.organisation = organisation;
		this.audit = audit;
	}

	/** True when the batch came in on no purchase bill (opening stock): its credit must be given, not worked out. */
	@Transactional(readOnly = true)
	public boolean needsOpeningItc(Integer businessId, Long batchId) {
		return claimsInput(businessId) && invoices.receivedLinesOfBatch(businessId, batchId).isEmpty();
	}

	/**
	 * Reverses the credit of {@code units} of a batch, once for {@code sourceKey}. Nothing is reversed for a business
	 * that takes no credit, or for units whose bills took none. Opening stock needs {@code opening}, else the step
	 * is refused (ITC_NEEDED) so the credit is never guessed; a zero amount records that none was taken.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Optional<ItcReversal> reverse(Integer businessId, Integer branchId, Long batchId, int units, String reason,
			String sourceType, Long sourceId, String sourceKey, OpeningItc opening, LocalDate day) {
		Optional<ItcReversal> done = reversals.findByBusinessIdAndSourceKey(businessId, sourceKey);
		if (done.isPresent()) {
			return done;
		}
		if (units <= 0 || !claimsInput(businessId)) {
			return Optional.empty();
		}
		List<PurchaseInvoiceLine> lines = invoices.receivedLinesOfBatch(businessId, batchId);
		BigDecimal cgst, sgst, igst, cess;
		String basis;
		if (lines.isEmpty()) {
			if (opening == null) {
				throw ErpException.conflict("ITC_NEEDED", "This batch is opening stock with no purchase bill, so its input"
						+ " tax credit cannot be worked out. Enter the CGST, SGST and IGST credit taken on these " + units
						+ " units (0 if none was taken).");
			}
			if (money(opening.cgst()).signum() < 0 || money(opening.sgst()).signum() < 0 || money(opening.igst()).signum() < 0) {
				throw ErpException.invalid("The credit to reverse cannot be below zero");
			}
			cgst = money(opening.cgst());
			sgst = money(opening.sgst());
			igst = money(opening.igst());
			cess = BigDecimal.ZERO.setScale(2);
			basis = ItcReversal.OPENING;
		} else {
			// the credit the bills took for this batch, and the units they brought in
			BigDecimal pc = BigDecimal.ZERO, ps = BigDecimal.ZERO, pi = BigDecimal.ZERO, pcess = BigDecimal.ZERO;
			long received = 0;
			for (PurchaseInvoiceLine l : lines) {
				received += l.receivedUnits();
				if (l.getInvoice().getItcStatus() == null) {
					continue;
				}
				pc = pc.add(l.getTax().getCgst());
				ps = ps.add(l.getTax().getSgst());
				pi = pi.add(l.getTax().getIgst());
				pcess = pcess.add(l.getTax().getCess());
			}
			if (received <= 0) {
				return Optional.empty();
			}
			// never more than is left of the batch's credit after earlier reversals
			List<ItcReversal> before = reversals.findByBusinessIdAndBatchId(businessId, batchId);
			cgst = capped(share(pc, units, received), pc, before.stream().map(ItcReversal::getCgst).toList());
			sgst = capped(share(ps, units, received), ps, before.stream().map(ItcReversal::getSgst).toList());
			igst = capped(share(pi, units, received), pi, before.stream().map(ItcReversal::getIgst).toList());
			cess = capped(share(pcess, units, received), pcess, before.stream().map(ItcReversal::getCess).toList());
			basis = ItcReversal.PURCHASE;
		}
		ItcReversal r = new ItcReversal();
		r.setBusinessId(businessId);
		r.setBranchId(branchId);
		r.setReason(reason);
		r.setSourceType(sourceType);
		r.setSourceId(sourceId);
		r.setSourceKey(sourceKey);
		r.setBatchId(batchId);
		r.setUnits(units);
		r.setBasis(basis);
		r.setReversalDate(day);
		r.setCgst(cgst);
		r.setSgst(sgst);
		r.setIgst(igst);
		r.setCess(cess);
		r = reversals.saveAndFlush(r);
		BigDecimal total = r.total();
		if (total.signum() > 0) {
			String text = "Input tax credit reversed: " + units + " units, " + reason.toLowerCase().replace('_', ' ');
			List<Leg> legs = new ArrayList<>();
			legs.add(Leg.debit(PostingRoles.STOCK_WRITE_OFF, total, text));
			addCredit(legs, PostingRoles.INPUT_CGST, cgst, text);
			addCredit(legs, PostingRoles.INPUT_SGST, sgst, text);
			addCredit(legs, PostingRoles.INPUT_IGST, igst.add(cess), text);
			JournalEntry e = posting.post(new Posting(branchId, day, SOURCE, r.getId(), "itc-reversal:" + sourceKey, text,
					legs));
			r.setJournalEntryId(e.getId());
			r.setRegistrationId(e.getRegistrationId());
		}
		audit.record("ItcReversal", r.getId(), "REVERSE", null, Map.of("batch", batchId, "units", units, "reason", reason,
				"total", total));
		return Optional.of(r);
	}

	@Transactional(readOnly = true)
	public List<ItcReversal> list(Integer businessId, Integer branchId) {
		return reversals.findByBusinessIdAndBranchIdOrderByIdDesc(businessId, branchId);
	}

	private boolean claimsInput(Integer businessId) {
		return organisation.requireSettings(businessId).getGstScheme() == GstScheme.REGULAR;
	}

	private static void addCredit(List<Leg> legs, String role, BigDecimal amount, String text) {
		if (amount.signum() > 0) {
			legs.add(Leg.credit(role, amount, text));
		}
	}

	static BigDecimal share(BigDecimal credit, int units, long received) {
		return credit.multiply(BigDecimal.valueOf(units)).divide(BigDecimal.valueOf(received), 2, RoundingMode.HALF_UP);
	}

	static BigDecimal capped(BigDecimal share, BigDecimal credit, List<BigDecimal> earlier) {
		BigDecimal left = credit;
		for (BigDecimal e : earlier) {
			left = left.subtract(e);
		}
		return share.min(left.max(BigDecimal.ZERO)).setScale(2, RoundingMode.HALF_UP);
	}

	private static BigDecimal money(BigDecimal v) {
		return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
	}
}
