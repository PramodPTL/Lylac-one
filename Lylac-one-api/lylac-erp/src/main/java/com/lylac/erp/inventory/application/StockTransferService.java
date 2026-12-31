package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.BookService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.JournalEntry;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.GstCalculator;
import com.lylac.erp.gst.application.GstService;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;
import com.lylac.erp.inventory.domain.InventoryMovement;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.inventory.domain.StockTransfer;
import com.lylac.erp.inventory.domain.StockTransferLine;
import com.lylac.erp.inventory.infrastructure.InventoryBalanceRepository;
import com.lylac.erp.inventory.infrastructure.StockTransferRepository;
import com.lylac.erp.numbering.application.NumberingService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstRegistration;
import com.lylac.erp.organisation.domain.GstScheme;

/**
 * Stock moved between two branches of a business (GST fix plan phase 9, R4). Within one GSTIN (or a business with no
 * GST registration) the stock moves on a delivery challan with no tax. Between two GSTINs, which are always in two
 * states, the sending branch issues a tax invoice with IGST at the product's rate on the batch cost, and the
 * receiving branch takes the same tax as input credit when it accepts the stock. A composition business may not move
 * stock between states.
 *
 * <p>Sending posts, under the sending GSTIN: debit stock in transit, credit stock (and output IGST). Receiving posts,
 * under the receiving GSTIN: debit stock (and input IGST), credit stock in transit. So each GSTIN's books carry its own
 * side, and the transit account clears when the stock arrives.
 */
@Service
public class StockTransferService {

	public static final String SOURCE = "TRANSFER";
	private static final int MAX_LINES = 200;

	public record LineInput(Long batchId, int quantity) {
	}

	public record TransferInput(Integer toBranchId, String note, List<LineInput> lines) {
	}

	private final StockTransferRepository transfers;
	private final InventoryService inventory;
	private final InventoryBalanceRepository balances;
	private final OrganisationService organisation;
	private final GstService gst;
	private final PostingService posting;
	private final BookService books;
	private final NumberingService numbering;
	private final AuditService audit;

	public StockTransferService(StockTransferRepository transfers, InventoryService inventory,
			InventoryBalanceRepository balances, OrganisationService organisation, GstService gst, PostingService posting,
			BookService books, NumberingService numbering, AuditService audit) {
		this.transfers = transfers;
		this.inventory = inventory;
		this.balances = balances;
		this.organisation = organisation;
		this.gst = gst;
		this.posting = posting;
		this.books = books;
		this.numbering = numbering;
		this.audit = audit;
	}

	/** Sends stock from the current branch: the stock leaves now and waits in transit until it is received. */
	@Transactional
	public StockTransfer send(TransferInput in) {
		ErpContext c = ErpContextHolder.current();
		Integer from = c.branchId();
		if (in.toBranchId() == null) {
			throw ErpException.invalid("Choose the branch the stock goes to");
		}
		if (in.toBranchId().equals(from)) {
			throw ErpException.invalid("Stock goes to another branch");
		}
		organisation.branch(c.businessId(), in.toBranchId());
		if (in.lines() == null || in.lines().isEmpty()) {
			throw ErpException.invalid("Add at least one batch");
		}
		if (in.lines().size() > MAX_LINES) {
			throw ErpException.invalid("A transfer has at most " + MAX_LINES + " lines");
		}
		LocalDate today = LocalDate.now();
		BusinessSettings s = organisation.requireSettings(c.businessId());
		String fromState = organisation.branchState(c.businessId(), from);
		String toState = organisation.branchState(c.businessId(), in.toBranchId());
		boolean interstate = fromState != null && toState != null && !fromState.equals(toState);
		if (interstate && s.getGstScheme() == GstScheme.COMPOSITION) {
			throw ErpException.conflict("COMPOSITION_INTERSTATE", "A composition business cannot move stock to a branch"
					+ " in another state");
		}
		// a registered business's branches each need their state's registration (BRANCH_NOT_REGISTERED otherwise)
		Optional<GstRegistration> fromReg = organisation.documentRegistration(c.businessId(), from, today);
		Optional<GstRegistration> toReg = organisation.documentRegistration(c.businessId(), in.toBranchId(), today);
		boolean taxInvoice = s.getGstScheme() == GstScheme.REGULAR && fromReg.isPresent() && toReg.isPresent()
				&& !fromReg.get().getId().equals(toReg.get().getId());
		if (interstate && s.getGstScheme() == GstScheme.REGULAR && !taxInvoice) {
			throw ErpException.conflict("BRANCH_NOT_REGISTERED", "Both branches need their state's GST registration"
					+ " before stock can move between states");
		}

		StockTransfer t = new StockTransfer();
		t.setBusinessId(c.businessId());
		t.setKind(taxInvoice ? StockTransfer.TAX_INVOICE : StockTransfer.CHALLAN);
		t.setStatus(StockTransfer.SENT);
		t.setFromBranchId(from);
		t.setToBranchId(in.toBranchId());
		fromReg.ifPresent(r -> {
			t.setFromRegistrationId(r.getId());
			t.setFromGstin(r.getGstin());
		});
		toReg.ifPresent(r -> {
			t.setToRegistrationId(r.getId());
			t.setToGstin(r.getGstin());
		});
		t.setPlaceOfSupply(toState);
		t.setTransferDate(today);
		t.setNote(in.note() == null || in.note().isBlank() ? null : trim(in.note().trim(), 300));
		t.setNumber(numbering.next(c.businessId(), from, taxInvoice ? "ST" : "DC", today));

		Set<Long> seen = new HashSet<>();
		int lineNo = 0;
		BigDecimal stockOut = BigDecimal.ZERO;
		for (LineInput li : in.lines()) {
			if (li.quantity() <= 0) {
				throw ErpException.invalid("Quantities must be more than 0");
			}
			InventoryBatch b = inventory.requireBatch(c.businessId(), li.batchId());
			if (!b.getBranchId().equals(from)) {
				throw ErpException.notFound("Batch");
			}
			if (!seen.add(b.getId())) {
				throw ErpException.invalid("Batch " + b.getBatchNo() + " is listed twice");
			}
			BigDecimal cost = b.getPurchaseCost() == null ? BigDecimal.ZERO : b.getPurchaseCost();
			// the value moved is the change in the batch's carried value, so the stock account stays exact
			InventoryBalance bal = balances.lockByBatchIds(c.businessId(), List.of(b.getId())).get(0);
			int held = bal.getOnHand() + bal.getQuarantined();
			BigDecimal value = InventoryService.carriedValue(held, cost)
					.subtract(InventoryService.carriedValue(held - li.quantity(), cost));
			StockTransferLine l = new StockTransferLine();
			l.setBusinessId(c.businessId());
			l.setLineNo(++lineNo);
			l.setProductId(b.getProductId());
			l.setBatchId(b.getId());
			l.setQuantity(li.quantity());
			l.setUnitCost(cost);
			TaxSnapshot tax = taxInvoice
					? gst.forProduct(c.businessId(), from, b.getProductId(), value, GstCalculator.Mode.EXCLUSIVE, toState, true,
							today)
					: null;
			l.setHsnCode(tax == null ? null : tax.getHsnCode());
			l.setTaxableValue(value);
			l.setGstRate(tax == null ? BigDecimal.ZERO : tax.getRate());
			l.setCgst(tax == null ? BigDecimal.ZERO : tax.getCgst());
			l.setSgst(tax == null ? BigDecimal.ZERO : tax.getSgst());
			l.setIgst(tax == null ? BigDecimal.ZERO : tax.getIgst());
			l.setCess(tax == null ? BigDecimal.ZERO : tax.getCess());
			l.setTaxCategory(tax == null ? "NON_GST" : tax.getCategory());
			t.addLine(l);
			stockOut = stockOut.add(value);
		}
		totals(t);
		StockTransfer saved = transfers.saveAndFlush(t);
		for (StockTransferLine l : saved.getLines()) {
			inventory.change(l.getBatchId(), MovementType.TRANSFER_OUT, -l.getQuantity(), 0, SOURCE, saved.getId(),
					"transfer-out:" + saved.getId() + ":" + l.getLineNo(), "Sent to another branch on " + saved.getNumber());
		}
		books.onSettingsChanged(c.businessId());
		String text = "Stock sent on " + saved.getNumber();
		List<Leg> legs = new ArrayList<>();
		legs.add(Leg.debit(PostingRoles.STOCK_IN_TRANSIT, stockOut.add(saved.tax()), text));
		legs.add(Leg.credit(PostingRoles.STOCK, stockOut, text));
		if (saved.tax().signum() > 0) {
			legs.add(Leg.credit(PostingRoles.OUTPUT_IGST, saved.getIgst().add(saved.getCess()), text));
		}
		if (stockOut.signum() > 0 || saved.tax().signum() > 0) {
			JournalEntry e = posting.post(new Posting(from, today, SOURCE, saved.getId(), "transfer-out:" + saved.getId(), text,
					legs));
			saved.setJournalEntryId(e.getId());
		}
		audit.record("StockTransfer", saved.getId(), "SEND", null, Map.of("to", saved.getToBranchId(), "kind",
				saved.getKind(), "total", saved.getGrandTotal()));
		return saved;
	}

	/** The receiving branch accepts the stock: it joins that branch's batches and, on a tax invoice, its credit. */
	@Transactional
	public StockTransfer receive(Long id) {
		ErpContext c = ErpContextHolder.current();
		StockTransfer t = transfers.lock(c.businessId(), id).orElseThrow(() -> ErpException.notFound("Transfer"));
		if (!c.owner() && !c.branchId().equals(t.getToBranchId())) {
			throw ErpException.notFound("Transfer");
		}
		if (!StockTransfer.SENT.equals(t.getStatus())) {
			throw ErpException.conflict("ALREADY_RECEIVED", "This transfer has been received");
		}
		LocalDate today = LocalDate.now();
		ErpContext there = new ErpContext(c.userId(), c.userName(), c.businessId(), t.getToBranchId(), null, c.owner(),
				c.platform(), c.system(), c.permissions(), c.branchIds());
		BigDecimal stockIn = ErpContextHolder.callAs(there, () -> {
			BigDecimal total = BigDecimal.ZERO;
			for (StockTransferLine l : t.getLines()) {
				InventoryBatch from = inventory.requireBatch(c.businessId(), l.getBatchId());
				Optional<InventoryBatch> existing = inventory.findBatch(l.getProductId(), from.getBatchNo());
				BigDecimal before = existing.map(this::carried).orElse(BigDecimal.ZERO);
				InventoryMovement m = inventory.receive(new InventoryService.BatchSpec(l.getProductId(), from.getBatchNo(),
						from.getMfgDate(), from.getExpiryDate(), l.getUnitCost(), from.getSellingPrice(), from.getMrp()),
						l.getQuantity(), MovementType.TRANSFER_IN, SOURCE, t.getId(), "transfer-in:" + t.getId() + ":"
								+ l.getLineNo());
				l.setToBatchId(m.getBatchId());
				InventoryBatch to = inventory.requireBatch(c.businessId(), m.getBatchId());
				total = total.add(carried(to).subtract(before));
			}
			return total;
		});
		t.setStatus(StockTransfer.RECEIVED);
		t.setReceivedDate(today);
		if (StockTransfer.TAX_INVOICE.equals(t.getKind()) && t.tax().signum() > 0) {
			// the receiving GSTIN's credit waits for the other GSTIN's return, as a supplier's bill does (B4)
			t.setItcStatus("PENDING");
		}
		books.onSettingsChanged(c.businessId());
		String text = "Stock received on " + t.getNumber();
		BigDecimal sent = t.getTaxableTotal();
		List<Leg> legs = new ArrayList<>();
		legs.add(Leg.debit(PostingRoles.STOCK, stockIn, text));
		if (t.tax().signum() > 0) {
			legs.add(Leg.debit(PostingRoles.INPUT_IGST, t.getIgst().add(t.getCess()), text));
		}
		legs.add(Leg.credit(PostingRoles.STOCK_IN_TRANSIT, sent.add(t.tax()), text));
		// a batch already held here at another cost averages, which can move its carried value by a paisa
		BigDecimal rounding = stockIn.subtract(sent);
		if (rounding.signum() > 0) {
			legs.add(Leg.credit(PostingRoles.STOCK_ADJUSTMENT, rounding, text));
		} else if (rounding.signum() < 0) {
			legs.add(Leg.debit(PostingRoles.STOCK_ADJUSTMENT, rounding.negate(), text));
		}
		if (sent.signum() > 0 || t.tax().signum() > 0 || stockIn.signum() > 0) {
			JournalEntry e = posting.post(new Posting(t.getToBranchId(), today, SOURCE, t.getId(), "transfer-in:" + t.getId(),
					text, legs));
			t.setReceiveJournalEntryId(e.getId());
		}
		audit.record("StockTransfer", t.getId(), "RECEIVE", null, Map.of("from", t.getFromBranchId()));
		return t;
	}

	@Transactional(readOnly = true)
	public List<StockTransfer> list() {
		ErpContext c = ErpContextHolder.current();
		return transfers.ofBranch(c.businessId(), c.branchId());
	}

	@Transactional(readOnly = true)
	public StockTransfer get(Long id) {
		ErpContext c = ErpContextHolder.current();
		StockTransfer t = transfers.findByBusinessIdAndId(c.businessId(), id)
				.orElseThrow(() -> ErpException.notFound("Transfer"));
		if (!c.owner() && !c.branchId().equals(t.getFromBranchId()) && !c.branchId().equals(t.getToBranchId())) {
			throw ErpException.notFound("Transfer");
		}
		t.getLines().size();
		return t;
	}

	/** Received tax-invoice transfers into one GSTIN up to a day, for GSTR-2B matching (GST fix plan B4). */
	@Transactional(readOnly = true)
	public List<StockTransfer> creditTransfers(Integer businessId, Long registrationId, LocalDate to) {
		return transfers.creditTransfers(businessId, registrationId, to);
	}

	/** Sets a received transfer's input tax credit status and month, as GSTR-2B matching does for a bill. */
	@Transactional
	public void setItc(Integer businessId, Long id, String status, LocalDate month) {
		StockTransfer t = transfers.lock(businessId, id).orElseThrow(() -> ErpException.notFound("Transfer"));
		if (t.getItcStatus() == null || "BLOCKED".equals(t.getItcStatus())) {
			return;
		}
		t.setItcStatus(status);
		t.setItcMonth(month);
	}

	private BigDecimal carried(InventoryBatch b) {
		InventoryBalance bal = balances.lockByBatchIds(b.getBusinessId(), List.of(b.getId())).get(0);
		return InventoryService.carriedValue(bal.getOnHand() + bal.getQuarantined(), b.getPurchaseCost());
	}

	private static void totals(StockTransfer t) {
		BigDecimal taxable = BigDecimal.ZERO, cgst = BigDecimal.ZERO, sgst = BigDecimal.ZERO, igst = BigDecimal.ZERO,
				cess = BigDecimal.ZERO;
		for (StockTransferLine l : t.getLines()) {
			taxable = taxable.add(l.getTaxableValue());
			cgst = cgst.add(l.getCgst());
			sgst = sgst.add(l.getSgst());
			igst = igst.add(l.getIgst());
			cess = cess.add(l.getCess());
		}
		t.setTaxableTotal(taxable.setScale(2, RoundingMode.HALF_UP));
		t.setCgst(cgst);
		t.setSgst(sgst);
		t.setIgst(igst);
		t.setCess(cess);
		t.setGrandTotal(taxable.add(cgst).add(sgst).add(igst).add(cess).setScale(2, RoundingMode.HALF_UP));
	}

	private static String trim(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}
}
