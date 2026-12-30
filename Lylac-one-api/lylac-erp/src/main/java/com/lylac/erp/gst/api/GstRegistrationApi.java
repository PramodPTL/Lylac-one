package com.lylac.erp.gst.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.gst.domain.GstStates;
import com.lylac.erp.gst.infrastructure.RegistrationReviewQuery;
import com.lylac.erp.organisation.application.GstRegistrationService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.GstRegistration;

/**
 * A business's GST registrations, one per state, and which branch belongs to which (ADR 0054, GST fix plan
 * phase 3). Changing a registration changes no issued document: each keeps the GSTIN printed on it.
 */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/gst/registrations")
@RequiresFeature(ErpFeatures.GST)
@RequiresErpPermission(ErpPermissions.GST_VIEW)
public class GstRegistrationApi {

	private final GstRegistrationService registrations;
	private final OrganisationService organisation;
	private final RegistrationReviewQuery review;

	public GstRegistrationApi(GstRegistrationService registrations, OrganisationService organisation,
			RegistrationReviewQuery review) {
		this.registrations = registrations;
		this.organisation = organisation;
		this.review = review;
	}

	public record RegistrationView(Long id, String stateCode, String stateName, String gstin, String tradeName,
			LocalDate activeFrom, LocalDate activeTo, boolean activeToday) {
		static RegistrationView of(GstRegistration r) {
			return new RegistrationView(r.getId(), r.getStateCode(), GstStates.nameOf(r.getStateCode()), r.getGstin(),
					r.getTradeName(), r.getActiveFrom(), r.getActiveTo(), r.activeOn(LocalDate.now()));
		}
	}

	/** A branch, its GST state and registration; needsRegistration when the business is registered elsewhere only. */
	public record BranchView(Integer branchId, String code, String name, String stateCode, String stateName,
			Long registrationId, String gstin, boolean needsRegistration) {
	}

	public record Overview(List<RegistrationView> registrations, List<BranchView> branches) {
	}

	public record RegistrationInput(String gstin, String tradeName, LocalDate activeFrom, LocalDate activeTo) {
	}

	public record LinkInput(Long registrationId) {
	}

	public record Review(List<RegistrationReviewQuery.Unlinked> documents, List<RegistrationReviewQuery.Unlinked> entries) {
	}

	@GetMapping
	@Transactional(readOnly = true)
	public Overview overview() {
		Integer business = ErpContextHolder.current().businessId();
		List<GstRegistration> all = registrations.list(business);
		Map<Long, GstRegistration> byId = all.stream().collect(Collectors.toMap(GstRegistration::getId, Function.identity()));
		boolean registered = all.stream().anyMatch(r -> r.activeOn(LocalDate.now()));
		List<BranchView> branches = organisation.branches(business).stream().map((Branch b) -> {
			GstRegistration r = b.getRegistrationId() == null ? null : byId.get(b.getRegistrationId());
			String state = organisation.branchState(business, b.getStoreId());
			return new BranchView(b.getStoreId(), b.getCode(), b.getName(), state,
					state == null ? null : GstStates.nameOf(state), r == null ? null : r.getId(),
					r == null ? null : r.getGstin(), registered && (r == null || !r.activeOn(LocalDate.now())));
		}).toList();
		return new Overview(all.stream().map(RegistrationView::of).toList(), branches);
	}

	@PostMapping
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	@Transactional
	public RegistrationView add(@RequestBody RegistrationInput in) {
		return RegistrationView.of(registrations.create(ErpContextHolder.current().businessId(), in.gstin(),
				in.tradeName(), in.activeFrom(), in.activeTo()));
	}

	@PutMapping("/{id}")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	@Transactional
	public RegistrationView update(@PathVariable Long id, @RequestBody RegistrationInput in) {
		return RegistrationView.of(registrations.update(ErpContextHolder.current().businessId(), id, in.gstin(),
				in.tradeName(), in.activeFrom(), in.activeTo()));
	}

	@PutMapping("/branches/{branchId}")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	@Transactional
	public Overview link(@PathVariable Integer branchId, @RequestBody LinkInput in) {
		registrations.link(ErpContextHolder.current().businessId(), branchId, in.registrationId());
		return overview();
	}

	/** Issued documents and GST journal entries with no registration (existing data to look at). */
	@GetMapping("/review")
	@Transactional(readOnly = true)
	public Review review() {
		Integer business = ErpContextHolder.current().businessId();
		return new Review(review.documents(business), review.gstEntries(business));
	}
}
