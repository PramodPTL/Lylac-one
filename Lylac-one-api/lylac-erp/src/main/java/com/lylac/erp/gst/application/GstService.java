package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.domain.GstRate;
import com.lylac.erp.gst.domain.TaxClass;
import com.lylac.erp.gst.domain.TaxClassRate;
import com.lylac.erp.gst.domain.TaxSnapshot;
import com.lylac.erp.gst.infrastructure.GstRateRepository;
import com.lylac.erp.organisation.application.BusinessSetup;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;

/**
 * GST registration, rates and the tax of a line (plan V4.1 to V4.4). Rates are dated, so a document
 * dated before a rate change uses the old rate, and an issued document keeps its snapshot.
 */
@Service
public class GstService implements BusinessSetup {

	/** The rate the tax is worked out with, and where it came from. */
	public record RateChoice(String hsnCode, BigDecimal rate, BigDecimal cessRate, String category, String source) {
	}

	private final GstRateRepository rates;
	private final CatalogService catalog;
	private final OrganisationService organisation;
	private final AuditService audit;
	private final TaxClassService taxClasses;

	public GstService(GstRateRepository rates, CatalogService catalog, OrganisationService organisation,
			AuditService audit, TaxClassService taxClasses) {
		this.taxClasses = taxClasses;
		this.rates = rates;
		this.catalog = catalog;
		this.organisation = organisation;
		this.audit = audit;
	}

	@Override
	@Transactional
	public void onActivated(Integer businessId) {
		seed(businessId);
	}

	/**
	 * Seeds the rate table from the rates the pharmacy entered on its products (plan V4.2): one rate per
	 * HSN code, the most common one when products disagree, from today. Existing codes are left alone.
	 */
	@Transactional
	public int seed(Integer businessId) {
		Map<String, Map<BigDecimal, Integer>> seen = new HashMap<>();
		for (ProductInfo p : catalog.all(businessId)) {
			if (p.hsnCode() != null && !p.hsnCode().isBlank() && p.gstRate() != null) {
				seen.computeIfAbsent(p.hsnCode().trim(), k -> new HashMap<>()).merge(p.gstRate().stripTrailingZeros(), 1,
						Integer::sum);
			}
		}
		int added = 0;
		for (Map.Entry<String, Map<BigDecimal, Integer>> e : seen.entrySet()) {
			if (!rates.findByBusinessIdAndHsnCodeOrderByEffectiveFromDesc(businessId, e.getKey()).isEmpty()) {
				continue;
			}
			BigDecimal rate = e.getValue().entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
			GstRate r = new GstRate();
			r.setBusinessId(businessId);
			r.setHsnCode(e.getKey());
			r.setRate(rate);
			r.setCategory(rate.signum() == 0 ? "NIL" : "TAXABLE");
			// from today: the rates on products are today's, so they say nothing about older bills (GST fix plan P4)
			r.setEffectiveFrom(LocalDate.now());
			r.setNote("From the rates entered on products");
			rates.save(r);
			added++;
		}
		return added;
	}

	@Transactional(readOnly = true)
	public List<GstRate> list(Integer businessId) {
		return rates.findByBusinessIdOrderByHsnCodeAscEffectiveFromDesc(businessId);
	}

	/** Adds a rate for an HSN code from a date; the rate in force before it ends the day before. */
	@Transactional
	public GstRate addRate(String hsnCode, BigDecimal rate, BigDecimal cessRate, String category, LocalDate from,
			String note) {
		ErpContext c = ErpContextHolder.current();
		String hsn = hsnCode == null ? "" : hsnCode.trim();
		if (!hsn.matches("\\d{4}|\\d{6}|\\d{8}")) {
			throw ErpException.invalid("An HSN code has 4, 6 or 8 digits");
		}
		String cat = category == null ? "TAXABLE" : category;
		if (!List.of("TAXABLE", "NIL", "EXEMPT").contains(cat)) {
			throw ErpException.invalid("Category is TAXABLE, NIL or EXEMPT");
		}
		BigDecimal r = rate == null ? BigDecimal.ZERO : rate;
		if (r.signum() < 0 || r.compareTo(BigDecimal.valueOf(40)) > 0) {
			throw ErpException.invalid("A GST rate is between 0 and 40 percent");
		}
		if (!"TAXABLE".equals(cat) && r.signum() != 0) {
			throw ErpException.invalid("Nil-rated and exempt goods carry no rate");
		}
		LocalDate start = from == null ? LocalDate.now() : from;
		List<GstRate> history = new java.util.ArrayList<>(
				rates.findByBusinessIdAndHsnCodeOrderByEffectiveFromDesc(c.businessId(), hsn));
		// a rate not yet in force on the same date was never used: it is replaced, not refused (GST fix plan P3)
		GstRate mistyped = history.stream().filter(h -> h.getEffectiveFrom().equals(start) && start.isAfter(LocalDate.now()))
				.findFirst().orElse(null);
		if (mistyped != null) {
			history.remove(mistyped);
			rates.delete(mistyped);
			rates.flush();
			audit.record("GstRate", mistyped.getId(), "CORRECT", Map.of("rate", mistyped.getRate()), Map.of("rate", r));
			history.stream().filter(h -> start.minusDays(1).equals(h.getEffectiveTo())).forEach(h -> h.setEffectiveTo(null));
		}
		for (GstRate h : history) {
			if (!h.getEffectiveFrom().isBefore(start)) {
				throw ErpException.conflict("LATER_RATE", "HSN " + hsn + " already has a rate from "
						+ h.getEffectiveFrom() + "; add rates in date order");
			}
		}
		history.stream().filter(h -> h.getEffectiveTo() == null).forEach(h -> h.setEffectiveTo(start.minusDays(1)));
		GstRate g = new GstRate();
		g.setBusinessId(c.businessId());
		g.setHsnCode(hsn);
		g.setRate(r);
		g.setCessRate(cessRate == null ? BigDecimal.ZERO : cessRate);
		g.setCategory(cat);
		g.setEffectiveFrom(start);
		g.setNote(note);
		g = rates.save(g);
		audit.record("GstRate", g.getId(), "CREATE", null, Map.of("hsn", hsn, "rate", r, "from", start.toString()));
		return g;
	}

	/**
	 * The rate for a product on a day: the product's own rate first, and the HSN rate table only when the
	 * product has none (GST fix plan phase 1, P1). Before this, the table overrode the product, so two
	 * products sharing an HSN code, one nil-rated and one at 5%, got the same rate.
	 */
	@Transactional(readOnly = true)
	public RateChoice rateFor(Integer businessId, String hsnCode, BigDecimal productRate, LocalDate day) {
		if (productRate != null) {
			return new RateChoice(hsnCode, productRate, BigDecimal.ZERO, productRate.signum() == 0 ? "NIL" : "TAXABLE",
					"PRODUCT");
		}
		if (hsnCode != null && !hsnCode.isBlank()) {
			Optional<GstRate> r = rates.findByBusinessIdAndHsnCodeOrderByEffectiveFromDesc(businessId, hsnCode.trim())
					.stream().filter(x -> x.appliesOn(day)).findFirst();
			if (r.isPresent()) {
				return new RateChoice(hsnCode.trim(), r.get().getRate(), r.get().getCessRate(), r.get().getCategory(),
						"RATE_TABLE");
			}
		}
		throw ErpException.conflict("NO_GST_RATE", "No GST rate for HSN " + hsnCode + "; add it under GST rates");
	}

	/**
	 * GST of a line for a product sold or bought in a branch (V4.1, V4.3). {@code otherState} is the
	 * buyer's state for a sale or the supplier's state for a purchase (null: same state as the branch).
	 */
	@Transactional(readOnly = true)
	public TaxSnapshot forProduct(Integer businessId, Integer branchId, Long productId, BigDecimal amount,
			GstCalculator.Mode mode, String otherState, boolean sale, LocalDate day) {
		ProductInfo p = catalog.product(businessId, productId);
		BusinessSettings s = organisation.requireSettings(businessId);
		String branchState = branchState(businessId, branchId, s);
		boolean composition = sale && s.getGstScheme() == GstScheme.COMPOSITION;
		boolean unregistered = sale && s.getGstScheme() == GstScheme.UNREGISTERED;
		String supplier = sale ? branchState : (otherState == null ? branchState : otherState);
		String place = sale ? (otherState == null ? branchState : otherState) : branchState;
		if (unregistered) {
			// a business outside GST charges none, so a product with no HSN rate can still be sold
			return GstCalculator.calculate(new GstCalculator.Input(p.hsnCode(), amount, BigDecimal.ZERO,
					BigDecimal.ZERO, "NON_GST", supplier, place, false, mode));
		}
		RateChoice rate = rateFor(businessId, p, day, s);
		return GstCalculator.calculate(new GstCalculator.Input(rate.hsnCode(), amount, rate.rate(), rate.cessRate(),
				rate.category(), supplier, place, composition, mode));
	}

	/** A purchase line's tax at the rate printed on the bill, and the rate the product had that day, if known. */
	public record PurchaseTax(TaxSnapshot tax, BigDecimal productRate) {
	}

	/**
	 * GST of a purchase line (GST fix plan B1): the bill's own GST % when given, else the product's rate on the bill
	 * date as before. The product's rate is returned beside it so the screen can warn when they differ; the product
	 * is never changed. With a printed rate, a product with no confirmed rate for that date is still accepted,
	 * because the supplier's bill is the record.
	 */
	@Transactional(readOnly = true)
	public PurchaseTax forPurchase(Integer businessId, Integer branchId, Long productId, BigDecimal amount,
			String supplierState, LocalDate day, BigDecimal printedRate) {
		ProductInfo p = catalog.product(businessId, productId);
		BusinessSettings s = organisation.requireSettings(businessId);
		String branchState = branchState(businessId, branchId, s);
		String supplier = supplierState == null ? branchState : supplierState;
		RateChoice expected = null;
		try {
			expected = rateFor(businessId, p, day, s);
		} catch (ErpException e) {
			if (printedRate == null) {
				throw e;
			}
		}
		if (printedRate == null) {
			return new PurchaseTax(GstCalculator.calculate(new GstCalculator.Input(expected.hsnCode(), amount,
					expected.rate(), expected.cessRate(), expected.category(), supplier, branchState, false,
					GstCalculator.Mode.EXCLUSIVE)), expected.rate());
		}
		if (printedRate.signum() < 0 || printedRate.compareTo(BigDecimal.valueOf(40)) > 0) {
			throw ErpException.invalid("GST % on a bill line must be between 0 and 40");
		}
		boolean same = expected != null && expected.rate().compareTo(printedRate) == 0;
		String hsn = expected != null ? expected.hsnCode() : p.hsnCode();
		String category = same ? expected.category() : printedRate.signum() > 0 ? "TAXABLE"
				: expected != null && !"TAXABLE".equals(expected.category()) ? expected.category() : "NIL";
		BigDecimal cess = same ? expected.cessRate() : BigDecimal.ZERO;
		return new PurchaseTax(GstCalculator.calculate(new GstCalculator.Input(hsn, amount, printedRate, cess, category,
				supplier, branchState, false, GstCalculator.Mode.EXCLUSIVE)), expected == null ? null : expected.rate());
	}

	/**
	 * The rate of a product on a day (ADR 0054): its tax class's rate when it has a class on that day, and a
	 * refusal when the class has no confirmed rate for the day. A product with no class keeps the phase 1 rule
	 * (its own rate, then the HSN table), unless the business has switched on {@code gst_strict}.
	 */
	@Transactional(readOnly = true)
	public RateChoice rateFor(Integer businessId, ProductInfo p, LocalDate day, BusinessSettings s) {
		Optional<TaxClassService.Assigned> assigned = taxClasses.classOf(businessId, p.productId(), day);
		if (assigned.isPresent()) {
			TaxClass c = assigned.get().taxClass();
			TaxClassRate r = taxClasses.rateOn(c.getId(), day).orElseThrow(() -> ErpException.conflict("NO_CONFIRMED_RATE",
					TaxClassService.noRate(c, day, p.name())));
			String hsn = assigned.get().assignment().getHsnCode() != null ? assigned.get().assignment().getHsnCode()
					: p.hsnCode();
			return new RateChoice(hsn, r.getRate(), r.getCessRate(), r.getCategory(), "TAX_CLASS");
		}
		if (s != null && s.isGstStrict()) {
			throw ErpException.conflict("NEEDS_GST_DETAILS", p.name()
					+ " has no tax class; give it one under GST, Needs GST details");
		}
		return rateFor(businessId, p.hsnCode(), p.gstRate(), day);
	}

	/** The branch's GST state: its registration's state, else its own, else the business's (ADR 0054). */
	public String branchState(Integer businessId, Integer branchId, BusinessSettings s) {
		String state = organisation.branchState(businessId, branchId);
		return state != null ? state : s.getStateCode();
	}
}
