package com.lylac.erp.purchasing.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.application.PostingService;
import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.GstinValidator;
import com.lylac.erp.purchasing.domain.Supplier;
import com.lylac.erp.purchasing.infrastructure.SupplierRepository;

/** Suppliers (plan V5.1) and their balances from the ledger (V5.5). */
@Service
public class SupplierService {

	public static final String PARTY = "SUPPLIER";

	private final SupplierRepository suppliers;
	private final PostingService posting;
	private final LedgerService ledger;
	private final AuditService audit;

	public SupplierService(SupplierRepository suppliers, PostingService posting, LedgerService ledger,
			AuditService audit) {
		this.suppliers = suppliers;
		this.posting = posting;
		this.ledger = ledger;
		this.audit = audit;
	}

	/** Sort keys of the supplier list (ADR 0050); the default is by name. */
	public static final com.lylac.erp.common.web.ErpPaging.Sorts SORTS = com.lylac.erp.common.web.ErpPaging.Sorts.by("name", org.springframework.data.domain.Sort.Direction.ASC, "name");

	/**
	 * One page of the business's suppliers (200 a page); without paging parameters every supplier,
	 * as before, because the supplier choices of bills and payments read this list whole.
	 */
	@Transactional(readOnly = true)
	public org.springframework.data.domain.Page<Supplier> page(Integer businessId, String q, com.lylac.erp.common.web.ErpPaging.Request request) {
		String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
		boolean paged = request != null && (request.page() != null || request.count() != null || request.size() != null);
		return suppliers.page(businessId, like, com.lylac.erp.common.web.ErpPaging.pageable(request,
				paged ? 200 : Integer.MAX_VALUE, SORTS));
	}

	@Transactional(readOnly = true)
	public List<Supplier> list(Integer businessId) {
		return suppliers.findByBusinessIdOrderByNameAsc(businessId);
	}

	@Transactional(readOnly = true)
	public Supplier get(Integer businessId, Long id) {
		return suppliers.findByBusinessIdAndId(businessId, id).orElseThrow(() -> ErpException.notFound("Supplier"));
	}

	/** Adds a supplier; an opening balance owed to it is posted once, against opening balances. */
	@Transactional
	public Supplier create(Supplier in) {
		ErpContext c = ErpContextHolder.current();
		Supplier s = new Supplier();
		s.setBusinessId(c.businessId());
		apply(c, s, in);
		BigDecimal opening = in.getOpeningBalance() == null ? BigDecimal.ZERO : PostingService.money(in.getOpeningBalance());
		if (opening.signum() < 0) {
			throw ErpException.invalid("An opening balance is what you owe the supplier; it cannot be negative");
		}
		s.setOpeningBalance(opening);
		s = suppliers.save(s);
		if (opening.signum() > 0) {
			String text = "Opening balance owed to " + s.getName();
			posting.post(new Posting(c.branchId(), LocalDate.now(), "SUPPLIER_OPENING", s.getId(),
					"supplier-opening:" + s.getId(), text, List.of(
							Leg.debit(PostingRoles.OPENING_BALANCE, opening, text),
							new Leg(PostingRoles.PAYABLE, null, java.math.BigDecimal.ZERO, opening, PARTY, s.getId(), text))));
		}
		audit.record("Supplier", s.getId(), "CREATE", null, Map.of("name", s.getName()));
		return s;
	}

	@Transactional
	public Supplier update(Long id, Supplier in) {
		ErpContext c = ErpContextHolder.current();
		Supplier s = get(c.businessId(), id);
		String before = s.getName();
		apply(c, s, in);
		s.setActive(in.isActive());
		audit.record("Supplier", s.getId(), "UPDATE", before, s.getName());
		return s;
	}

	private void apply(ErpContext c, Supplier s, Supplier in) {
		if (in.getName() == null || in.getName().isBlank()) {
			throw ErpException.invalid("A supplier needs a name");
		}
		s.setName(in.getName().trim());
		String gstin = in.getGstin() == null ? "" : in.getGstin().trim().toUpperCase();
		if (!gstin.isEmpty()) {
			if (!GstinValidator.isValid(gstin)) {
				throw ErpException.invalid("GSTIN is not valid");
			}
			suppliers.findByBusinessIdAndGstin(c.businessId(), gstin).filter(x -> !x.getId().equals(s.getId()))
					.ifPresent(x -> {
						throw ErpException.conflict("DUPLICATE_GSTIN", "Supplier " + x.getName() + " has this GSTIN");
					});
			s.setGstin(gstin);
			s.setStateCode(gstin.substring(0, 2));
		} else {
			s.setGstin(null);
			if (in.getStateCode() != null && !in.getStateCode().isBlank()) {
				if (!in.getStateCode().matches("\\d{2}")) {
					throw ErpException.invalid("A state code has two digits");
				}
				s.setStateCode(in.getStateCode());
			}
		}
		s.setGstType(gstType(in.getGstType(), s.getGstin()));
		s.setPhone(in.getPhone());
		s.setEmail(in.getEmail());
		s.setAddress(in.getAddress());
		s.setDrugLicence(in.getDrugLicence());
		if (in.getPaymentTermsDays() < 0 || in.getPaymentTermsDays() > 365) {
			throw ErpException.invalid("Payment terms are 0 to 365 days");
		}
		s.setPaymentTermsDays(in.getPaymentTermsDays());
	}

	/**
	 * The supplier's GST type (GST fix plan B2). Regular and composition suppliers are registered, so they need
	 * a GSTIN; an unregistered one has none. Not given, a GSTIN means regular, as bills treated it before.
	 */
	static String gstType(String asked, String gstin) {
		String type = asked == null || asked.isBlank() ? (gstin == null ? Supplier.UNREGISTERED : Supplier.REGULAR)
				: asked.trim().toUpperCase(java.util.Locale.ROOT);
		if (!java.util.List.of(Supplier.REGULAR, Supplier.COMPOSITION, Supplier.UNREGISTERED).contains(type)) {
			throw ErpException.invalid("GST type is REGULAR, COMPOSITION or UNREGISTERED");
		}
		if (Supplier.UNREGISTERED.equals(type) && gstin != null) {
			throw ErpException.invalid("A supplier with a GSTIN is registered: choose regular or composition");
		}
		if (!Supplier.UNREGISTERED.equals(type) && gstin == null) {
			throw ErpException.invalid("Enter the GSTIN of a " + type.toLowerCase(java.util.Locale.ROOT) + " supplier");
		}
		return type;
	}

	/** What the business owes each supplier, from the payables lines (V5.5). */
	@Transactional
	public Map<Long, BigDecimal> balances(Integer businessId) {
		return ledger.partyBalances(businessId, PostingRoles.PAYABLE, PARTY);
	}

	@Transactional
	public LedgerService.Ledger statement(Integer businessId, Long supplierId) {
		get(businessId, supplierId);
		return ledger.partyLedger(businessId, PostingRoles.PAYABLE, PARTY, supplierId);
	}
}
