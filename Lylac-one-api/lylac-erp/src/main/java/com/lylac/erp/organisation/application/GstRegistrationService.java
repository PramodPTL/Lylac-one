package com.lylac.erp.organisation.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstRegistration;
import com.lylac.erp.organisation.infrastructure.BranchRepository;
import com.lylac.erp.organisation.infrastructure.BusinessSettingsRepository;
import com.lylac.erp.organisation.infrastructure.GstRegistrationRepository;

/**
 * GST registrations of a business, one per state, and the branch each belongs to (ADR 0053, GST fix plan
 * phase 3). The business's GSTIN in its settings stays the registration of its home state, so the settings
 * screen keeps working; more states are added here.
 */
@Service
public class GstRegistrationService {

	private final GstRegistrationRepository registrations;
	private final BranchRepository branches;
	private final BusinessSettingsRepository settings;
	private final AuditService audit;

	public GstRegistrationService(GstRegistrationRepository registrations, BranchRepository branches,
			BusinessSettingsRepository settings, AuditService audit) {
		this.registrations = registrations;
		this.branches = branches;
		this.settings = settings;
		this.audit = audit;
	}

	@Transactional(readOnly = true)
	public List<GstRegistration> list(Integer businessId) {
		return registrations.findByBusinessIdOrderByStateCodeAsc(businessId);
	}

	@Transactional(readOnly = true)
	public GstRegistration require(Integer businessId, Long id) {
		return registrations.findByBusinessIdAndId(businessId, id).orElseThrow(() -> ErpException.notFound("Registration"));
	}

	@Transactional(readOnly = true)
	public Optional<GstRegistration> find(Integer businessId, Long id) {
		return id == null ? Optional.empty() : registrations.findByBusinessIdAndId(businessId, id);
	}

	/** True when the business holds a registration in force on the day. */
	@Transactional(readOnly = true)
	public boolean registeredOn(Integer businessId, LocalDate day) {
		return registrations.findByBusinessIdOrderByStateCodeAsc(businessId).stream().anyMatch(r -> r.activeOn(day));
	}

	/** The branch's registration, if it has one. */
	@Transactional(readOnly = true)
	public Optional<GstRegistration> ofBranch(Integer businessId, Integer branchId) {
		Branch b = branch(businessId, branchId);
		return find(businessId, b.getRegistrationId());
	}

	/**
	 * The registration a GST document of the branch is issued under on the day. Empty when the business has no
	 * registration in force (an unregistered business). A registered business's branch without a registration
	 * in force for its state is refused: it cannot issue a GST document until it has one.
	 */
	@Transactional(readOnly = true)
	public Optional<GstRegistration> forDocument(Integer businessId, Integer branchId, LocalDate day) {
		if (!registeredOn(businessId, day)) {
			return Optional.empty();
		}
		Branch b = branch(businessId, branchId);
		Optional<GstRegistration> r = find(businessId, b.getRegistrationId());
		if (r.isEmpty() || !r.get().activeOn(day)) {
			throw ErpException.conflict("BRANCH_NOT_REGISTERED", b.getName() + " has no GST registration in force for "
					+ "its state" + (b.getStateCode() == null ? "" : " (" + b.getStateCode() + ")")
					+ ". Add the GSTIN for that state under GST, Registrations, and link the branch to it.");
		}
		return r;
	}

	/** The branch's GST state: its registration's state, else its own state, else the business's. */
	@Transactional(readOnly = true)
	public String branchState(Integer businessId, Branch b, BusinessSettings s) {
		if (b.getRegistrationId() != null) {
			Optional<GstRegistration> r = find(businessId, b.getRegistrationId());
			if (r.isPresent()) {
				return r.get().getStateCode();
			}
		}
		if (b.getStateCode() != null) {
			return b.getStateCode();
		}
		return s == null ? null : s.getStateCode();
	}

	/** Adds a registration for a state; branches of that state that have none are linked to it. */
	@Transactional
	public GstRegistration create(Integer businessId, String gstin, String tradeName, LocalDate activeFrom,
			LocalDate activeTo) {
		String g = gstin(gstin);
		String state = g.substring(0, 2);
		if (registrations.findByBusinessIdAndStateCode(businessId, state).isPresent()) {
			throw ErpException.conflict("STATE_REGISTERED", "The business already has a GST registration for state "
					+ state + "; a business has one per state");
		}
		samePan(businessId, null, g);
		GstRegistration r = new GstRegistration();
		r.setBusinessId(businessId);
		r.setStateCode(state);
		r.setGstin(g);
		r.setTradeName(name(tradeName));
		dates(r, activeFrom, activeTo);
		registrations.save(r);
		BusinessSettings s = settings.findByBusinessId(businessId).orElse(null);
		for (Branch b : branches.findByBusinessIdOrderByHeadDescCodeAsc(businessId)) {
			if (b.getRegistrationId() == null && state.equals(b.getStateCode() != null ? b.getStateCode()
					: s == null ? null : s.getStateCode())) {
				b.setRegistrationId(r.getId());
			}
		}
		audit.record("GstRegistration", r.getId(), "CREATE", null, Map.of("state", state, "gstin", g));
		return r;
	}

	/**
	 * Corrects a registration's GSTIN (same state and PAN), trade name or dates. Issued documents keep the GSTIN
	 * printed on them.
	 */
	@Transactional
	public GstRegistration update(Integer businessId, Long id, String gstin, String tradeName, LocalDate activeFrom,
			LocalDate activeTo) {
		GstRegistration r = require(businessId, id);
		String before = r.getGstin();
		if (gstin != null && !gstin.isBlank()) {
			String g = gstin(gstin);
			if (!g.substring(0, 2).equals(r.getStateCode())) {
				throw ErpException.invalid("The GSTIN must start with the registration's state code " + r.getStateCode());
			}
			samePan(businessId, r.getId(), g);
			r.setGstin(g);
		}
		if (tradeName != null) {
			r.setTradeName(name(tradeName));
		}
		dates(r, activeFrom != null ? activeFrom : r.getActiveFrom(), activeTo);
		settings.findByBusinessId(businessId).ifPresent(s -> {
			if (before.equals(s.getGstin())) {
				s.setGstin(r.getGstin());
			}
		});
		audit.record("GstRegistration", r.getId(), "UPDATE", Map.of("gstin", before), Map.of("gstin", r.getGstin()));
		return r;
	}

	/** Links a branch to a registration of the business (null unlinks it). Its GST state becomes the registration's. */
	@Transactional
	public Branch link(Integer businessId, Integer branchId, Long registrationId) {
		Branch b = branch(businessId, branchId);
		if (registrationId == null) {
			b.setRegistrationId(null);
		} else {
			GstRegistration r = require(businessId, registrationId);
			b.setRegistrationId(r.getId());
			String home = settings.findByBusinessId(businessId).map(BusinessSettings::getStateCode).orElse(null);
			if (b.getStateCode() != null || !r.getStateCode().equals(home)) {
				b.setStateCode(r.getStateCode());
			}
		}
		audit.record("Branch", branchId, "GST_REGISTRATION", null,
				registrationId == null ? Map.of() : Map.of("registrationId", registrationId));
		return b;
	}

	/**
	 * Keeps the home state's registration in step with the GSTIN on the settings screen (today's single GSTIN):
	 * creates or corrects it, and links to it the branches that follow the business's state. A cleared GSTIN
	 * ends the home registration yesterday and unlinks its branches, as before when the business had no GSTIN.
	 */
	@Transactional
	public void homeGstinChanged(Integer businessId, String gstin, String previous, String legalName) {
		if (gstin == null) {
			if (previous != null) {
				registrations.findByBusinessIdOrderByStateCodeAsc(businessId).stream()
						.filter(r -> r.getGstin().equals(previous)).findFirst().ifPresent(r -> {
							LocalDate yesterday = LocalDate.now().minusDays(1);
							if (r.getActiveFrom() == null || !yesterday.isBefore(r.getActiveFrom())) {
								r.setActiveTo(yesterday);
							}
							for (Branch b : branches.findByBusinessIdOrderByHeadDescCodeAsc(businessId)) {
								if (r.getId().equals(b.getRegistrationId())) {
									b.setRegistrationId(null);
								}
							}
						});
			}
			return;
		}
		String state = gstin.substring(0, 2);
		GstRegistration home = registrations.findByBusinessIdAndStateCode(businessId, state).orElse(null);
		if (home == null) {
			samePan(businessId, null, gstin);
			home = new GstRegistration();
			home.setBusinessId(businessId);
			home.setStateCode(state);
			home.setGstin(gstin);
			home.setTradeName(name(legalName));
			registrations.save(home);
			audit.record("GstRegistration", home.getId(), "CREATE", null, Map.of("state", state, "gstin", gstin));
		} else {
			if (!home.getGstin().equals(gstin)) {
				samePan(businessId, home.getId(), gstin);
				home.setGstin(gstin);
			}
			home.setActiveTo(null);
		}
		for (Branch b : branches.findByBusinessIdOrderByHeadDescCodeAsc(businessId)) {
			if (b.getStateCode() == null || (state.equals(b.getStateCode()) && b.getRegistrationId() == null)) {
				b.setRegistrationId(home.getId());
			}
		}
	}

	/** Links a new branch to the registration of its state, if the business has one. */
	@Transactional
	public void linkNewBranch(Integer businessId, Branch b) {
		String state = b.getStateCode() != null ? b.getStateCode()
				: settings.findByBusinessId(businessId).map(BusinessSettings::getStateCode).orElse(null);
		if (state != null) {
			registrations.findByBusinessIdAndStateCode(businessId, state)
					.ifPresent(r -> b.setRegistrationId(r.getId()));
		}
	}

	/** A branch's own state was changed: it moves to the registration of the new state, or to none. */
	@Transactional
	public void branchStateChanged(Integer businessId, Branch b) {
		b.setRegistrationId(null);
		linkNewBranch(businessId, b);
	}

	private void samePan(Integer businessId, Long except, String gstin) {
		String pan = gstin.substring(2, 12);
		for (GstRegistration other : registrations.findByBusinessIdOrderByStateCodeAsc(businessId)) {
			if (!other.getId().equals(except) && !other.pan().equals(pan)) {
				throw ErpException.invalid("All GSTINs of a business share one PAN; " + other.getGstin() + " has PAN "
						+ other.pan());
			}
		}
	}

	private Branch branch(Integer businessId, Integer branchId) {
		return branches.findByBusinessIdAndStoreId(businessId, branchId).orElseThrow(() -> ErpException.notFound("Branch"));
	}

	private static String gstin(String in) {
		String g = in == null ? "" : in.trim().toUpperCase();
		if (!GstinValidator.isValid(g)) {
			throw ErpException.invalid("GSTIN is not valid");
		}
		return g;
	}

	private static String name(String in) {
		if (in == null || in.isBlank()) {
			return null;
		}
		String n = in.trim();
		if (n.length() > 120) {
			throw ErpException.invalid("Trade name can have at most 120 characters");
		}
		return n;
	}

	private static void dates(GstRegistration r, LocalDate from, LocalDate to) {
		if (from != null && to != null && to.isBefore(from)) {
			throw ErpException.invalid("A registration cannot end before it starts");
		}
		r.setActiveFrom(from);
		r.setActiveTo(to);
	}
}
