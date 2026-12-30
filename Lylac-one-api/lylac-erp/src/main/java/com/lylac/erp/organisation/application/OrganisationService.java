package com.lylac.erp.organisation.application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.access.application.AccessService;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.domain.FinancialYear;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.entitlement.application.EntitlementService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;
import com.lylac.erp.organisation.infrastructure.BranchRepository;
import com.lylac.erp.organisation.infrastructure.BusinessSettingsRepository;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Businesses and branches (plan V1.2, decision D2): a business is a top-level MerchantStore and its
 * branches are the store itself (head branch) and its child stores.
 */
@Service
public class OrganisationService {

	private final BusinessSettingsRepository settings;
	private final BranchRepository branches;
	private final MerchantStoreService stores;
	private final AccessService access;
	private final EntitlementService entitlements;
	private final AuditService audit;
	private final ApplicationEventPublisher events;
	private final ObjectProvider<BusinessSetup> setups;
	private final GstRegistrationService registrations;

	public OrganisationService(BusinessSettingsRepository settings, BranchRepository branches,
			MerchantStoreService stores, AccessService access, EntitlementService entitlements, AuditService audit,
			ApplicationEventPublisher events, ObjectProvider<BusinessSetup> setups,
			GstRegistrationService registrations) {
		this.registrations = registrations;
		this.settings = settings;
		this.branches = branches;
		this.stores = stores;
		this.access = access;
		this.entitlements = entitlements;
		this.audit = audit;
		this.events = events;
		this.setups = setups;
	}

	/** The business of a store: its top-most ancestor (decision D2). */
	public static MerchantStore businessOf(MerchantStore store) {
		MerchantStore s = store;
		while (s.getParent() != null) {
			s = s.getParent();
		}
		return s;
	}

	@Transactional(readOnly = true)
	public Optional<BusinessSettings> settings(Integer businessId) {
		return settings.findByBusinessId(businessId);
	}

	@Transactional(readOnly = true)
	public BusinessSettings requireSettings(Integer businessId) {
		return settings.findByBusinessId(businessId)
				.orElseThrow(() -> ErpException.conflict("ERP_NOT_ACTIVE", "The ERP is not activated for this business"));
	}

	/** Every business that activated the ERP (scheduled jobs that run for all businesses). */
	@Transactional(readOnly = true)
	public List<Integer> activatedBusinesses() {
		return settings.activatedBusinessIds();
	}

	@Transactional(readOnly = true)
	public List<Branch> branches(Integer businessId) {
		return branches.findByBusinessIdOrderByHeadDescCodeAsc(businessId);
	}

	/** Locks the business for one-off setup work inside the caller's transaction; returns its settings. */
	@Transactional(propagation = Propagation.MANDATORY)
	public BusinessSettings lockBusiness(Integer businessId) {
		return settings.lockByBusinessId(businessId).orElseThrow(() -> ErpException.conflict("NOT_ACTIVATED",
				"The ERP is not activated for this business"));
	}

	@Transactional(readOnly = true)
	public Branch branch(Integer businessId, Integer branchId) {
		return branches.findByBusinessIdAndStoreId(businessId, branchId)
				.orElseThrow(() -> ErpException.notFound("Branch"));
	}

	/**
	 * Activates the ERP for a business (idempotent): settings, a branch row per store, seeded roles,
	 * the default plan, then the BusinessActivatedEvent for per-module setup.
	 */
	@Transactional
	public BusinessSettings activate(Integer businessId) {
		Optional<BusinessSettings> existing = settings.findByBusinessId(businessId);
		if (existing.isPresent()) {
			syncBranches(businessId);
			return existing.get();
		}
		MerchantStore business = store(businessId);
		if (business.getParent() != null) {
			throw ErpException.invalid("Only a top-level store can be activated as a business");
		}
		BusinessSettings s = new BusinessSettings();
		s.setBusinessId(businessId);
		s.setLegalName(business.getStorename());
		String gstin = business.getGstNumber() == null ? null : business.getGstNumber().trim().toUpperCase();
		if (GstinValidator.isValid(gstin)) {
			s.setGstin(gstin);
			s.setStateCode(gstin.substring(0, 2));
		} else {
			s.setGstScheme(GstScheme.UNREGISTERED);
		}
		settings.save(s);
		syncBranches(businessId);
		if (s.getGstin() != null) {
			registrations.homeGstinChanged(businessId, s.getGstin(), null, s.getLegalName());
		}
		access.seedRoles(businessId);
		entitlements.subscribeDefault(businessId);
		audit.record("Business", businessId, "ERP_ACTIVATED", null, java.util.Map.of("legalName", s.getLegalName()));
		setups.orderedStream().forEach(setup -> setup.onActivated(businessId));
		// notification only: Shopizer delivers application events on another thread
		events.publishEvent(new BusinessActivatedEvent(businessId));
		return s;
	}

	/** Adds a branch row for every child store that has none yet. */
	@Transactional
	public List<Branch> syncBranches(Integer businessId) {
		MerchantStore business = store(businessId);
		List<MerchantStore> all = new ArrayList<>();
		all.add(business);
		try {
			all.addAll(stores.listChildren(business.getCode(), 0, 500).getContent());
		} catch (Exception e) {
			throw new IllegalStateException("Cannot list the branches of " + business.getCode(), e);
		}
		String stateCode = settings.findByBusinessId(businessId).map(BusinessSettings::getStateCode).orElse(null);
		int n = branches.findByBusinessIdOrderByHeadDescCodeAsc(businessId).size();
		for (MerchantStore store : all) {
			if (branches.findByStoreId(store.getId()).isPresent()) {
				continue;
			}
			Branch b = new Branch();
			b.setBusinessId(businessId);
			b.setStoreId(store.getId());
			boolean head = store.getId().equals(businessId);
			b.setHead(head);
			String code = head ? "MAIN" : "BR" + (++n + 1);
			while (branches.existsByBusinessIdAndCode(businessId, code)) {
				code = "BR" + (++n + 1);
			}
			b.setCode(code);
			b.setShortCode(shortCode(businessId, code));
			b.setName(store.getStorename());
			b.setStateCode(stateCode);
			registrations.linkNewBranch(businessId, b);
			branches.save(b);
		}
		return branches.findByBusinessIdOrderByHeadDescCodeAsc(businessId);
	}

	@Transactional
	public BusinessSettings updateSettings(Integer businessId, BusinessSettings changes) {
		BusinessSettings s = requireSettings(businessId);
		var before = java.util.Map.of("gstScheme", s.getGstScheme(), "prescriptionEnforced", s.isPrescriptionEnforced(),
				"creditSales", s.isCreditSalesEnabled());
		if (changes.getLegalName() != null && !changes.getLegalName().isBlank()) {
			s.setLegalName(changes.getLegalName().trim());
		}
		if (changes.getGstScheme() != null) {
			s.setGstScheme(changes.getGstScheme());
		}
		if (changes.getGstin() != null) {
			String gstin = changes.getGstin().trim().toUpperCase();
			if (!gstin.isEmpty() && !GstinValidator.isValid(gstin)) {
				throw ErpException.invalid("GSTIN is not valid");
			}
			String previous = s.getGstin();
			s.setGstin(gstin.isEmpty() ? null : gstin);
			if (!gstin.isEmpty()) {
				s.setStateCode(gstin.substring(0, 2));
			}
			if (!java.util.Objects.equals(previous, s.getGstin())) {
				// the home state's registration follows the settings GSTIN (ADR 0053)
				registrations.homeGstinChanged(businessId, s.getGstin(), previous, s.getLegalName());
			}
		}
		if (changes.getFinancialYearStartMonth() >= 1 && changes.getFinancialYearStartMonth() <= 12) {
			s.setFinancialYearStartMonth(changes.getFinancialYearStartMonth());
		}
		s.setPrescriptionEnforced(changes.isPrescriptionEnforced());
		s.setCreditSalesEnabled(changes.isCreditSalesEnabled());
		if (changes.getMaxDiscountPercent() >= 0 && changes.getMaxDiscountPercent() <= 100) {
			s.setMaxDiscountPercent(changes.getMaxDiscountPercent());
		}
		if (changes.getExpiryAlertDays() > 0) {
			s.setExpiryAlertDays(changes.getExpiryAlertDays());
		}
		if (changes.getCountVarianceLimit() > 0) {
			s.setCountVarianceLimit(changes.getCountVarianceLimit());
		}
		audit.record("BusinessSettings", businessId, "UPDATE", before, java.util.Map.of("gstScheme", s.getGstScheme(),
				"prescriptionEnforced", s.isPrescriptionEnforced(), "creditSales", s.isCreditSalesEnabled()));
		setups.orderedStream().forEach(setup -> setup.onSettingsChanged(businessId));
		return s;
	}

	/** Sets how GST applies to delivery charges (GST fix plan S4); there is no default. */
	@Transactional
	public BusinessSettings setDeliveryGstTreatment(Integer businessId, String treatment) {
		BusinessSettings s = requireSettings(businessId);
		if (treatment == null || !(BusinessSettings.DELIVERY_SAME_AS_GOODS.equals(treatment)
				|| BusinessSettings.DELIVERY_SEPARATE_SERVICE.equals(treatment))) {
			throw ErpException.invalid("Choose SAME_AS_GOODS or SEPARATE_SERVICE");
		}
		String before = s.getDeliveryGstTreatment();
		s.setDeliveryGstTreatment(treatment);
		audit.record("BusinessSettings", businessId, "DELIVERY_GST", before == null ? java.util.Map.of()
				: java.util.Map.of("treatment", before), java.util.Map.of("treatment", treatment));
		return s;
	}

	@Transactional
	public Branch updateBranch(Integer businessId, Integer branchId, String name, String stateCode,
			Integer reservationTimeoutHours, Boolean active) {
		Branch b = branch(businessId, branchId);
		if (name != null && !name.isBlank()) {
			b.setName(name.trim());
		}
		if (stateCode != null) {
			if (!stateCode.matches("\\d{2}")) {
				throw ErpException.invalid("State code must be two digits");
			}
			b.setStateCode(stateCode);
			registrations.branchStateChanged(businessId, b);
		}
		if (reservationTimeoutHours != null) {
			if (reservationTimeoutHours < 1 || reservationTimeoutHours > 168) {
				throw ErpException.invalid("Reservation timeout must be 1 to 168 hours");
			}
			b.setReservationTimeoutHours(reservationTimeoutHours);
		}
		if (active != null) {
			if (b.isHead() && !active) {
				throw ErpException.invalid("The head branch cannot be deactivated");
			}
			b.setActive(active);
		}
		audit.record("Branch", branchId, "UPDATE", null, java.util.Map.of("name", b.getName(), "active", b.isActive()));
		return b;
	}

	@Transactional(readOnly = true)
	public FinancialYear financialYear(Integer businessId, LocalDate day) {
		int start = settings.findByBusinessId(businessId).map(BusinessSettings::getFinancialYearStartMonth).orElse(4);
		return FinancialYear.of(day, start);
	}

	/**
	 * The GST registration a document of the branch is issued under on the day (ADR 0053): empty for an
	 * unregistered business; refused (BRANCH_NOT_REGISTERED) for a registered business's branch that has none.
	 */
	@Transactional(readOnly = true)
	public Optional<com.lylac.erp.organisation.domain.GstRegistration> documentRegistration(Integer businessId,
			Integer branchId, LocalDate day) {
		return registrations.forDocument(businessId, branchId, day);
	}

	/** The branch's registration if it has one, without refusing (documents that carry no GST). */
	@Transactional(readOnly = true)
	public Optional<com.lylac.erp.organisation.domain.GstRegistration> branchRegistration(Integer businessId,
			Integer branchId) {
		return registrations.ofBranch(businessId, branchId);
	}

	/** A registration of the business by id, if it exists. */
	@Transactional(readOnly = true)
	public Optional<com.lylac.erp.organisation.domain.GstRegistration> registration(Integer businessId, Long id) {
		return registrations.find(businessId, id);
	}

	/** The branch's GST state: its registration's state, else its own, else the business's (ADR 0053). */
	@Transactional(readOnly = true)
	public String branchState(Integer businessId, Integer branchId) {
		BusinessSettings s = settings.findByBusinessId(businessId).orElse(null);
		if (branchId == null) {
			return s == null ? null : s.getStateCode();
		}
		return registrations.branchState(businessId, branch(businessId, branchId), s);
	}

	@Transactional(readOnly = true)
	public String branchCode(Integer businessId, Integer branchId) {
		return branch(businessId, branchId).getCode();
	}

	/** The branch's code of at most three characters, used in GST document numbers (GST fix plan S3). */
	public String branchShortCode(Integer businessId, Integer branchId) {
		return branch(businessId, branchId).getShortCode();
	}

	/**
	 * A free short code for a new branch: MN1 for the head branch, the code itself when it has three
	 * characters or fewer (BR2), B and the number for BR10 to BR99, else three hex digits counted up until
	 * free. Migration V40 gave existing branches theirs the same way.
	 */
	String shortCode(Integer businessId, String code) {
		String candidate = "MAIN".equals(code) ? "MN1"
				: code.length() <= 3 ? code : code.matches("BR\\d{2}") ? "B" + code.substring(2) : null;
		if (candidate != null && !branches.existsByBusinessIdAndShortCode(businessId, candidate)) {
			return candidate;
		}
		for (int i = 1; i < 4096; i++) {
			String hex = String.format("%03X", i);
			if (!branches.existsByBusinessIdAndShortCode(businessId, hex)) {
				return hex;
			}
		}
		throw ErpException.conflict("NO_SHORT_CODE", "No free branch code is left for document numbers");
	}

	private MerchantStore store(Integer id) {
		MerchantStore store;
		try {
			store = stores.getById(id);
		} catch (Exception e) {
			store = null;
		}
		if (store == null) {
			throw ErpException.notFound("Business");
		}
		return store;
	}
}
