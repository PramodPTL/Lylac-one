package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.domain.GstRate;
import com.lylac.erp.gst.domain.ProductTaxClass;
import com.lylac.erp.gst.domain.TaxClass;
import com.lylac.erp.gst.domain.TaxClassRate;
import com.lylac.erp.gst.infrastructure.GstRateRepository;
import com.lylac.erp.gst.infrastructure.ProductTaxClassRepository;
import com.lylac.erp.gst.infrastructure.TaxClassRateRepository;
import com.lylac.erp.gst.infrastructure.TaxClassRepository;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;

/**
 * Tax classes on products (GST fix plan phase 2, ADR 0054). The platform keeps one list of classes, each with
 * dated rates; a business puts each product in a class, with its HSN code, from a date. A line's rate is then its
 * class's rate on the document date, and a date the class has no rate for refuses the document.
 */
@Service
public class TaxClassService {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
	private static final BigDecimal MAX_RATE = BigDecimal.valueOf(40);

	/** A class with its rates, newest first, and the rate in force today (null when none). */
	public record ClassView(TaxClass taxClass, List<TaxClassRate> rates, TaxClassRate current) {
	}

	/** A product's class in force on a day, with the class itself. */
	public record Assigned(ProductTaxClass assignment, TaxClass taxClass) {
	}

	/**
	 * A product that needs GST details (phase 2): no class in force today, or no HSN code while the business is
	 * registered. {@code suggestedClassId} comes from the HSN code and is only a suggestion.
	 */
	public record NeedsDetails(Long productId, Integer storeId, String sku, String name, String hsnCode,
			BigDecimal gstRate, Long taxClassId, boolean missingHsn, boolean missingClass, Long suggestedClassId) {
	}

	private final TaxClassRepository classes;
	private final TaxClassRateRepository rates;
	private final ProductTaxClassRepository assignments;
	private final GstRateRepository hsnRates;
	private final CatalogService catalog;
	private final OrganisationService organisation;
	private final AuditService audit;

	public TaxClassService(TaxClassRepository classes, TaxClassRateRepository rates,
			ProductTaxClassRepository assignments, GstRateRepository hsnRates, CatalogService catalog,
			OrganisationService organisation, AuditService audit) {
		this.classes = classes;
		this.rates = rates;
		this.assignments = assignments;
		this.hsnRates = hsnRates;
		this.catalog = catalog;
		this.organisation = organisation;
		this.audit = audit;
	}

	// ---------------------------------------------------------------- the platform list

	/** Every class, by name, with its rates; pharmacies read it, the platform edits it. */
	@Transactional(readOnly = true)
	public List<ClassView> list() {
		List<TaxClass> all = classes.findAllByOrderByNameAsc();
		Map<Long, List<TaxClassRate>> byClass = new HashMap<>();
		if (!all.isEmpty()) {
			for (TaxClassRate r : rates.findByTaxClassIdInOrderByEffectiveFromDesc(all.stream().map(TaxClass::getId).toList())) {
				byClass.computeIfAbsent(r.getTaxClassId(), k -> new ArrayList<>()).add(r);
			}
		}
		LocalDate today = LocalDate.now();
		return all.stream().map(c -> {
			List<TaxClassRate> own = byClass.getOrDefault(c.getId(), List.of());
			return new ClassView(c, own, own.stream().filter(r -> r.appliesOn(today)).findFirst().orElse(null));
		}).toList();
	}

	@Transactional(readOnly = true)
	public TaxClass requireClass(Long id) {
		if (id == null) {
			throw ErpException.invalid("Choose a tax class");
		}
		return classes.findById(id).orElseThrow(() -> ErpException.notFound("Tax class"));
	}

	/** Adds a class (platform admin). The code is upper case letters, digits and _. */
	@Transactional
	public TaxClass createClass(String code, String name, String hsnPrefixes) {
		String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
		if (!c.matches("[A-Z0-9_]{2,40}")) {
			throw ErpException.invalid("A class code is 2 to 40 capital letters, digits or _");
		}
		if (classes.findByCode(c).isPresent()) {
			throw ErpException.conflict("DUPLICATE_TAX_CLASS", "Tax class " + c + " already exists");
		}
		TaxClass t = new TaxClass();
		t.setCode(c);
		apply(t, name, hsnPrefixes, true);
		t = classes.save(t);
		audit.record("TaxClass", t.getId(), "CREATE", null, Map.of("code", c, "name", t.getName()));
		return t;
	}

	/** Renames a class, changes its HSN beginnings or switches it off (platform admin). The code stays. */
	@Transactional
	public TaxClass updateClass(Long id, String name, String hsnPrefixes, boolean active) {
		TaxClass t = requireClass(id);
		String before = t.getName();
		apply(t, name, hsnPrefixes, active);
		audit.record("TaxClass", t.getId(), "UPDATE", before, Map.of("name", t.getName(), "active", t.isActive()));
		return t;
	}

	private static void apply(TaxClass t, String name, String hsnPrefixes, boolean active) {
		String n = name == null ? "" : name.trim();
		if (n.isEmpty() || n.length() > 120) {
			throw ErpException.invalid("A class name is 1 to 120 characters");
		}
		String prefixes = hsnPrefixes == null ? null : hsnPrefixes.replace(" ", "");
		if (prefixes != null && prefixes.isEmpty()) {
			prefixes = null;
		}
		if (prefixes != null && (prefixes.length() > 400 || !prefixes.matches("\\d{2,8}(,\\d{2,8})*"))) {
			throw ErpException.invalid("HSN beginnings are 2 to 8 digits, separated by commas");
		}
		t.setName(n);
		t.setHsnPrefixes(prefixes);
		t.setActive(active);
	}

	/**
	 * Adds a rate to a class from a date (platform admin). The rate in force before it ends the day before. Rates
	 * go in date order; a rate not yet in force on the same date is corrected instead (GST fix plan P3).
	 */
	@Transactional
	public TaxClassRate addRate(Long classId, BigDecimal rate, BigDecimal cessRate, String category, LocalDate from,
			String note) {
		TaxClass t = requireClass(classId);
		String cat = category(category);
		BigDecimal r = rate(rate, cat);
		BigDecimal cess = cessRate == null ? BigDecimal.ZERO : cessRate;
		if (cess.signum() < 0 || cess.compareTo(MAX_RATE) > 0) {
			throw ErpException.invalid("A cess rate is between 0 and 40 percent");
		}
		if (!"TAXABLE".equals(cat) && cess.signum() != 0) {
			throw ErpException.invalid("Nil-rated and exempt goods carry no cess");
		}
		if (from == null) {
			throw ErpException.invalid("Give the date the rate starts");
		}
		List<TaxClassRate> history = rates.findByTaxClassIdOrderByEffectiveFromDesc(classId);
		LocalDate today = LocalDate.now();
		for (TaxClassRate h : history) {
			if (h.getEffectiveFrom().equals(from)) {
				if (!from.isAfter(today)) {
					throw ErpException.conflict("RATE_IN_USE", "The rate from " + DAY.format(from)
							+ " is already in force; end it and add a new rate instead");
				}
				// not in force yet, so no document used it: correct it
				h.setRate(r);
				h.setCessRate(cess);
				h.setCategory(cat);
				h.setNote(note(note));
				audit.record("TaxClassRate", h.getId(), "CORRECT", null, Map.of("class", t.getCode(), "rate", r,
						"from", from.toString()));
				return h;
			}
			if (h.getEffectiveFrom().isAfter(from)) {
				throw ErpException.conflict("LATER_RATE", t.getName() + " already has a rate from "
						+ DAY.format(h.getEffectiveFrom()) + "; add rates in date order");
			}
		}
		history.stream().filter(h -> h.getEffectiveTo() == null || !h.getEffectiveTo().isBefore(from))
				.forEach(h -> h.setEffectiveTo(from.minusDays(1)));
		TaxClassRate n = new TaxClassRate();
		n.setTaxClassId(classId);
		n.setRate(r);
		n.setCessRate(cess);
		n.setCategory(cat);
		n.setEffectiveFrom(from);
		n.setNote(note(note));
		n = rates.save(n);
		audit.record("TaxClassRate", n.getId(), "CREATE", null, Map.of("class", t.getCode(), "rate", r,
				"from", from.toString()));
		return n;
	}

	/**
	 * Ends a rate on a day (platform admin): from the next day the class has no rate until a new one is added. A
	 * rate cannot end before today, so no date already billed loses its rate (GST fix plan P3).
	 */
	@Transactional
	public TaxClassRate endRate(Long rateId, LocalDate to) {
		TaxClassRate r = rates.findById(rateId).orElseThrow(() -> ErpException.notFound("Rate"));
		if (to == null || to.isBefore(LocalDate.now()) || to.isBefore(r.getEffectiveFrom())) {
			throw ErpException.invalid("A rate ends today or later, and not before it starts");
		}
		if (r.getEffectiveTo() != null && r.getEffectiveTo().isBefore(LocalDate.now())) {
			throw ErpException.conflict("RATE_ENDED", "This rate has already ended");
		}
		r.setEffectiveTo(to);
		audit.record("TaxClassRate", r.getId(), "END", null, Map.of("to", to.toString()));
		return r;
	}

	/** The class's rate on a day, if it has one. */
	@Transactional(readOnly = true)
	public Optional<TaxClassRate> rateOn(Long classId, LocalDate day) {
		return rates.findByTaxClassIdOrderByEffectiveFromDesc(classId).stream().filter(r -> r.appliesOn(day)).findFirst();
	}

	// ---------------------------------------------------------------- products of a business

	/** The product's class in force on a day, if it has one. */
	@Transactional(readOnly = true)
	public Optional<Assigned> classOf(Integer businessId, Long productId, LocalDate day) {
		return assignments.findByBusinessIdAndProductIdOrderByEffectiveFromDesc(businessId, productId).stream()
				.filter(a -> a.appliesOn(day)).findFirst()
				.map(a -> new Assigned(a, classes.findById(a.getTaxClassId()).orElseThrow()));
	}

	/**
	 * Puts products of the business in a class from a date (default today); each product's class before it ends
	 * the day before. {@code hsnCode}, when given, is saved with the class for every product; otherwise each keeps
	 * its own. A product of another business is not found.
	 */
	@Transactional
	public List<ProductTaxClass> assign(Integer businessId, Collection<Long> productIds, Long classId, String hsnCode,
			LocalDate from) {
		TaxClass t = requireClass(classId);
		if (!t.isActive()) {
			throw ErpException.invalid("Tax class " + t.getName() + " is switched off");
		}
		if (productIds == null || productIds.isEmpty()) {
			throw ErpException.invalid("Choose at least one product");
		}
		String hsn = hsn(hsnCode);
		LocalDate start = from == null ? LocalDate.now() : from;
		boolean registered = registered(businessId);
		Long user = ErpContextHolder.currentOrNull() == null ? null : ErpContextHolder.current().userId();
		List<ProductTaxClass> out = new ArrayList<>();
		for (Long productId : new java.util.LinkedHashSet<>(productIds)) {
			ProductInfo p = catalog.product(businessId, productId);
			String code = hsn != null ? hsn : p.hsnCode();
			if (registered && code == null) {
				throw ErpException.invalid(p.name() + " needs an HSN code before it gets a tax class");
			}
			List<ProductTaxClass> history = assignments.findByBusinessIdAndProductIdOrderByEffectiveFromDesc(businessId,
					productId);
			Optional<ProductTaxClass> same = history.stream().filter(a -> a.getEffectiveFrom().equals(start)).findFirst();
			if (same.isPresent()) {
				if (same.get().getTaxClassId().equals(classId) && java.util.Objects.equals(same.get().getHsnCode(), code)) {
					out.add(same.get());
					continue;
				}
				throw ErpException.conflict("CLASS_SAME_DAY", p.name() + " already got a class from " + DAY.format(start)
						+ "; choose another start date");
			}
			if (history.stream().anyMatch(a -> a.getEffectiveFrom().isAfter(start))) {
				throw ErpException.conflict("LATER_CLASS", p.name() + " already has a class from a later date");
			}
			history.stream().filter(a -> a.getEffectiveTo() == null || !a.getEffectiveTo().isBefore(start))
					.forEach(a -> a.setEffectiveTo(start.minusDays(1)));
			ProductTaxClass a = new ProductTaxClass();
			a.setBusinessId(businessId);
			a.setProductId(productId);
			a.setTaxClassId(classId);
			a.setHsnCode(code);
			a.setEffectiveFrom(start);
			a.setAssignedBy(user);
			out.add(assignments.save(a));
			audit.record("ProductTaxClass", productId, "ASSIGN", null, Map.of("class", t.getCode(),
					"from", start.toString()));
		}
		return out;
	}

	/**
	 * Products of the business that need GST details: no class in force today, or no HSN code while the business
	 * is registered for GST (phase 2, "Needs GST details").
	 */
	@Transactional(readOnly = true)
	public List<NeedsDetails> needsDetails(Integer businessId) {
		boolean registered = registered(businessId);
		LocalDate today = LocalDate.now();
		Map<Long, ProductTaxClass> current = currentClasses(businessId, today);
		List<TaxClass> active = classes.findAllByOrderByNameAsc().stream().filter(TaxClass::isActive).toList();
		List<NeedsDetails> out = new ArrayList<>();
		for (ProductInfo p : catalog.all(businessId)) {
			ProductTaxClass a = current.get(p.productId());
			String hsn = a != null && a.getHsnCode() != null ? a.getHsnCode() : p.hsnCode();
			boolean missingHsn = registered && hsn == null;
			boolean missingClass = a == null;
			if (missingHsn || missingClass) {
				out.add(new NeedsDetails(p.productId(), p.storeId(), p.sku(), p.name(), hsn, p.gstRate(),
						a == null ? null : a.getTaxClassId(), missingHsn, missingClass,
						suggest(active, hsn).map(TaxClass::getId).orElse(null)));
			}
		}
		return out;
	}

	/** The class a code is suggested for: the active class with the longest matching HSN beginning, if any. */
	@Transactional(readOnly = true)
	public Optional<TaxClass> suggest(String hsnCode) {
		return suggest(classes.findAllByOrderByNameAsc().stream().filter(TaxClass::isActive).toList(), hsnCode);
	}

	private static Optional<TaxClass> suggest(List<TaxClass> active, String hsn) {
		if (hsn == null) {
			return Optional.empty();
		}
		return active.stream().filter(c -> c.matchLength(hsn) > 0)
				.max(Comparator.comparingInt((TaxClass c) -> c.matchLength(hsn)));
	}

	/**
	 * Moving existing data (plan, "Moving existing data", step 2): gives a product its suggested class only when
	 * its own rate, its HSN table rate (if any) and the class's rate today all agree. Every other product stays on
	 * the "Needs GST details" list. Returns how many products got a class.
	 */
	@Transactional
	public int assignWhereAgreed(Integer businessId) {
		LocalDate today = LocalDate.now();
		int done = 0;
		for (NeedsDetails n : needsDetails(businessId)) {
			if (!n.missingClass() || n.suggestedClassId() == null || n.gstRate() == null || n.hsnCode() == null) {
				continue;
			}
			Optional<TaxClassRate> classRate = rateOn(n.suggestedClassId(), today);
			if (classRate.isEmpty() || classRate.get().getRate().compareTo(n.gstRate()) != 0) {
				continue;
			}
			Optional<GstRate> table = hsnRates.findByBusinessIdAndHsnCodeOrderByEffectiveFromDesc(businessId, n.hsnCode())
					.stream().filter(r -> r.appliesOn(today)).findFirst();
			if (table.isPresent() && table.get().getRate().compareTo(n.gstRate()) != 0) {
				continue;
			}
			assign(businessId, List.of(n.productId()), n.suggestedClassId(), n.hsnCode(), today);
			done++;
		}
		return done;
	}

	private Map<Long, ProductTaxClass> currentClasses(Integer businessId, LocalDate day) {
		Map<Long, ProductTaxClass> out = new LinkedHashMap<>();
		for (ProductTaxClass a : assignments.findByBusinessIdOrderByProductIdAscEffectiveFromDesc(businessId)) {
			if (a.appliesOn(day)) {
				out.putIfAbsent(a.getProductId(), a);
			}
		}
		return out;
	}

	/** The classes in force today of some products, by product id. */
	@Transactional(readOnly = true)
	public Map<Long, ProductTaxClass> currentClasses(Integer businessId, Collection<Long> productIds) {
		Map<Long, ProductTaxClass> out = new HashMap<>();
		if (productIds == null || productIds.isEmpty()) {
			return out;
		}
		LocalDate today = LocalDate.now();
		for (ProductTaxClass a : assignments.findByBusinessIdAndProductIdInOrderByEffectiveFromDesc(businessId, productIds)) {
			if (a.appliesOn(today)) {
				out.putIfAbsent(a.getProductId(), a);
			}
		}
		return out;
	}

	/** True when the business is registered for GST (regular or composition), so its products need an HSN code. */
	@Transactional(readOnly = true)
	public boolean registered(Integer businessId) {
		BusinessSettings s = organisation.settings(businessId).orElse(null);
		return s != null && s.getGstScheme() != GstScheme.UNREGISTERED;
	}

	private static String category(String category) {
		String cat = category == null ? "TAXABLE" : category.trim().toUpperCase(Locale.ROOT);
		if (!List.of("TAXABLE", "NIL", "EXEMPT").contains(cat)) {
			throw ErpException.invalid("Category is TAXABLE, NIL or EXEMPT");
		}
		return cat;
	}

	private static BigDecimal rate(BigDecimal rate, String cat) {
		BigDecimal r = rate == null ? BigDecimal.ZERO : rate;
		if (r.signum() < 0 || r.compareTo(MAX_RATE) > 0 || r.stripTrailingZeros().scale() > 2) {
			throw ErpException.invalid("A GST rate is between 0 and 40 percent, with at most two decimals");
		}
		if (!"TAXABLE".equals(cat) && r.signum() != 0) {
			throw ErpException.invalid("Nil-rated and exempt goods carry no rate");
		}
		return r;
	}

	static String hsn(String hsnCode) {
		String h = hsnCode == null || hsnCode.isBlank() ? null : hsnCode.trim();
		if (h != null && !h.matches("\\d{4}|\\d{6}|\\d{8}")) {
			throw ErpException.invalid("An HSN code has 4, 6 or 8 digits");
		}
		return h;
	}

	private static String note(String note) {
		String n = note == null || note.isBlank() ? null : note.trim();
		if (n != null && n.length() > 200) {
			throw ErpException.invalid("A note is up to 200 characters");
		}
		return n;
	}

	/** "No confirmed GST rate for Medicine, standard on 1 Jul 2025 (product Dolo 650)". */
	static String noRate(TaxClass c, LocalDate day, String product) {
		return "No confirmed GST rate for " + c.getName() + " on " + DAY.format(day) + " (product " + product
				+ "); a platform admin adds it under tax classes";
	}
}
