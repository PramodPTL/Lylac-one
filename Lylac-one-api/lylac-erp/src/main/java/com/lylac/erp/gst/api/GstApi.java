package com.lylac.erp.gst.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.gst.application.GstCalculator;
import com.lylac.erp.gst.application.GstService;
import com.lylac.erp.gst.domain.GstRate;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;

/** GST registration, rate table and a tax preview (plan V4.1 to V4.3). Nothing here files anything (D17). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/gst")
@RequiresFeature(ErpFeatures.GST)
@RequiresErpPermission(ErpPermissions.GST_VIEW)
public class GstApi {

	private final GstService gst;
	private final OrganisationService organisation;

	private final com.lylac.erp.gst.application.GstReportService reports;
	private final com.lylac.erp.gst.application.TaxClassService taxClasses;
	private final tools.jackson.databind.ObjectMapper json = new tools.jackson.databind.ObjectMapper();

	public GstApi(GstService gst, OrganisationService organisation, com.lylac.erp.gst.application.GstReportService reports,
			com.lylac.erp.gst.application.TaxClassService taxClasses) {
		this.taxClasses = taxClasses;
		this.reports = reports;
		this.gst = gst;
		this.organisation = organisation;
	}

	public record BranchState(Integer branchId, String code, String name, String stateCode) {
	}

	public record Registration(String gstScheme, String gstin, String stateCode, List<BranchState> branches,
			String deliveryGstTreatment) {
	}

	public record DeliveryTreatment(String treatment) {
	}

	public record RateView(Long id, String hsnCode, BigDecimal rate, BigDecimal cessRate, String category,
			LocalDate effectiveFrom, LocalDate effectiveTo, String note) {
		static RateView of(GstRate r) {
			return new RateView(r.getId(), r.getHsnCode(), r.getRate(), r.getCessRate(), r.getCategory(),
					r.getEffectiveFrom(), r.getEffectiveTo(), r.getNote());
		}
	}

	public record NewRate(String hsnCode, BigDecimal rate, BigDecimal cessRate, String category, LocalDate effectiveFrom,
			String note) {
	}

	/** A preview: a product (its HSN and rate apply) or an HSN code with a rate. */
	public record Preview(Long productId, String hsnCode, BigDecimal rate, BigDecimal amount, boolean inclusive,
			String otherState, boolean sale, LocalDate date) {
	}

	public record SnapshotView(String hsnCode, String category, BigDecimal taxableValue, BigDecimal rate,
			BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess, BigDecimal tax, BigDecimal total) {
		static SnapshotView of(TaxSnapshot s) {
			return new SnapshotView(s.getHsnCode(), s.getCategory(), s.getTaxableValue(), s.getRate(), s.getCgst(),
					s.getSgst(), s.getIgst(), s.getCess(), s.tax(), s.total());
		}
	}

	@GetMapping("/registration")
	public Registration registration() {
		ErpContext c = ErpContextHolder.current();
		BusinessSettings s = organisation.requireSettings(c.businessId());
		List<BranchState> branches = organisation.branches(c.businessId()).stream()
				.map((Branch b) -> new BranchState(b.getStoreId(), b.getCode(), b.getName(),
						organisation.branchState(c.businessId(), b.getStoreId())))
				.toList();
		return new Registration(s.getGstScheme().name(), s.getGstin(), s.getStateCode(), branches,
				s.getDeliveryGstTreatment());
	}

	/**
	 * How GST applies to delivery charges (GST fix plan S4): SAME_AS_GOODS or SEPARATE_SERVICE, as the business's
	 * chartered accountant decides. Until one is set the charge stays off invoices and the GST page warns. Issued
	 * invoices keep the treatment they were raised with.
	 */
	@org.springframework.web.bind.annotation.PutMapping("/delivery-treatment")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	public Registration deliveryTreatment(@RequestBody DeliveryTreatment in) {
		organisation.setDeliveryGstTreatment(ErpContextHolder.current().businessId(), in.treatment());
		return registration();
	}

	@GetMapping("/rates")
	public List<RateView> rates() {
		return gst.list(ErpContextHolder.current().businessId()).stream().map(RateView::of).toList();
	}

	@PostMapping("/rates")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	public RateView addRate(@RequestBody NewRate r) {
		return RateView.of(gst.addRate(r.hsnCode(), r.rate(), r.cessRate(), r.category(), r.effectiveFrom(), r.note()));
	}

	@PostMapping("/rates/seed")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	public Map<String, Integer> seed() {
		return Map.of("added", gst.seed(ErpContextHolder.current().businessId()));
	}

	// ---------------------------------------------------------------- tax classes (GST fix plan phase 2)

	/** The platform's tax classes with their rates, to choose from; only a platform admin edits them. */
	@GetMapping("/tax-classes")
	public List<TaxClassViews.ClassView> taxClasses() {
		return taxClasses.list().stream().filter(v -> v.taxClass().isActive()).map(TaxClassViews.ClassView::of).toList();
	}

	/** The class an HSN code is suggested for, if any. A suggestion is never applied by itself. */
	@GetMapping("/tax-classes/suggest")
	public Map<String, Object> suggest(@RequestParam String hsn) {
		return taxClasses.suggest(hsn == null ? null : hsn.trim())
				.<Map<String, Object>>map(c -> Map.of("taxClassId", c.getId(), "code", c.getCode(), "name", c.getName()))
				.orElse(Map.of());
	}

	/** Products of the business with no tax class in force today, or no HSN code while registered. */
	@GetMapping("/needs-details")
	public List<com.lylac.erp.gst.application.TaxClassService.NeedsDetails> needsDetails() {
		return taxClasses.needsDetails(ErpContextHolder.current().businessId());
	}

	/** Puts products of the business in a tax class from a date (default today). */
	@PostMapping("/product-classes")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	public Map<String, Integer> assign(@RequestBody TaxClassViews.Assignment a) {
		return Map.of("assigned", taxClasses.assign(ErpContextHolder.current().businessId(), a.productIds(),
				a.taxClassId(), a.hsnCode(), a.effectiveFrom()).size());
	}

	/** Gives the suggested class to every product whose own rate, HSN table rate and class rate agree. */
	@PostMapping("/product-classes/agreed")
	@RequiresErpPermission(ErpPermissions.GST_MANAGE)
	public Map<String, Integer> assignAgreed() {
		return Map.of("assigned", taxClasses.assignWhereAgreed(ErpContextHolder.current().businessId()));
	}

	@PostMapping("/calculate")
	public SnapshotView calculate(@RequestBody Preview p) {
		ErpContext c = ErpContextHolder.current();
		if (p.amount() == null || p.amount().signum() < 0) {
			throw ErpException.invalid("Give an amount of 0 or more");
		}
		LocalDate day = p.date() == null ? LocalDate.now() : p.date();
		GstCalculator.Mode mode = p.inclusive() ? GstCalculator.Mode.INCLUSIVE : GstCalculator.Mode.EXCLUSIVE;
		if (p.productId() != null) {
			return SnapshotView.of(gst.forProduct(c.businessId(), c.branchId(), p.productId(), p.amount(), mode,
					p.otherState(), p.sale(), day));
		}
		BusinessSettings s = organisation.requireSettings(c.businessId());
		GstService.RateChoice rate = gst.rateFor(c.businessId(), p.hsnCode(), p.rate(), day);
		String branchState = gst.branchState(c.businessId(), c.branchId(), s);
		String supplier = p.sale() ? branchState : (p.otherState() == null ? branchState : p.otherState());
		String place = p.sale() ? (p.otherState() == null ? branchState : p.otherState()) : branchState;
		boolean composition = p.sale() && s.getGstScheme() == com.lylac.erp.organisation.domain.GstScheme.COMPOSITION;
		try {
			return SnapshotView.of(GstCalculator.calculate(new GstCalculator.Input(rate.hsnCode(), p.amount(),
					rate.rate(), rate.cessRate(), rate.category(), supplier, place, composition, mode)));
		} catch (IllegalArgumentException e) {
			throw ErpException.invalid(e.getMessage());
		}
	}

	/**
	 * GST return data for a period (plan V8.3; GST fix plan phase 7): the owner sees one GSTIN at a time (the home
	 * registration unless {@code registrationId} names another) for a month or a quarter; a branch view, or a business
	 * with no registration, sees its branch or business.
	 */
	@GetMapping("/returns")
	public com.lylac.erp.gst.application.GstReportService.GstReturnData returns(
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "false") boolean branchOnly, @RequestParam(required = false) Long registrationId) {
		com.lylac.erp.common.context.ErpContext c = com.lylac.erp.common.context.ErpContextHolder.current();
		boolean whole = c.owner() && !branchOnly;
		return reports.report(c.businessId(), from, to, whole ? null : c.branchId(), whole ? registrationId : null);
	}

	/**
	 * The same data as a JSON file, one section as CSV, or the whole of it as one Excel workbook for the chartered
	 * accountant ({@code format=xlsx}). Nothing is sent to any portal (D17).
	 */
	@GetMapping("/returns/export")
	public org.springframework.http.ResponseEntity<byte[]> export(
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "false") boolean branchOnly, @RequestParam(defaultValue = "json") String format,
			@RequestParam(required = false) String section, @RequestParam(required = false) Long registrationId) {
		com.lylac.erp.gst.application.GstReportService.GstReturnData d = returns(from, to, branchOnly, registrationId);
		String kind = format.toLowerCase(java.util.Locale.ROOT);
		String base = "gst-" + (d.gstin() == null ? "" : d.gstin() + "-") + d.from() + "-to-" + d.to();
		byte[] body;
		String name;
		org.springframework.http.MediaType type;
		switch (kind) {
		case "csv" -> {
			body = reports.csv(d, section).getBytes(java.nio.charset.StandardCharsets.UTF_8);
			name = base + "-" + section.toLowerCase(java.util.Locale.ROOT) + ".csv";
			type = org.springframework.http.MediaType.parseMediaType("text/csv");
		}
		case "xlsx" -> {
			body = com.lylac.erp.gst.application.GstWorkbook.of(d);
			name = base + ".xlsx";
			type = org.springframework.http.MediaType
					.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		}
		case "json" -> {
			body = json.writeValueAsBytes(d);
			name = base + ".json";
			type = org.springframework.http.MediaType.APPLICATION_JSON;
		}
		default -> throw ErpException.invalid("Format is json, csv or xlsx");
		}
		return org.springframework.http.ResponseEntity.ok().contentType(type)
				.header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + name).body(body);
	}
}
