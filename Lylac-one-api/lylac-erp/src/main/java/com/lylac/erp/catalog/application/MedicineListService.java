package com.lylac.erp.catalog.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.domain.GlobalProduct;
import com.lylac.erp.catalog.domain.GlobalProductPack;
import com.lylac.erp.catalog.domain.ProductProfile;
import com.lylac.erp.catalog.infrastructure.GlobalProductRepository;
import com.lylac.erp.catalog.infrastructure.ProductProfileRepository;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.web.ErpPaging;
import com.lylac.erp.gst.application.TaxClassService;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacySchedules;

/**
 * Lylac-One's shared medicine list (docs/v2/medicine-list-plan.md): platform admins write it, every pharmacy reads
 * it. It holds what is the same in every pharmacy, never a price or a stock.
 */
@Service
public class MedicineListService {

	public static final String ACTIVE = "ACTIVE";
	public static final String RETIRED = "RETIRED";

	/** The most medicines one load may hold. */
	public static final int LOAD_LIMIT = 2000;

	private static final int SEARCH = 50;
	private static final int NAME = 100;
	private static final int COMPOSITION = 500;

	private static final ErpPaging.Sorts SORTS = ErpPaging.Sorts.by("name", Sort.Direction.ASC, "name")
			.and("manufacturer", "manufacturer", "name").and("created", "createdAt");

	private final GlobalProductRepository medicines;
	private final ProductProfileRepository profiles;
	private final TaxClassService taxClasses;
	private final AuditService audit;

	public MedicineListService(GlobalProductRepository medicines, ProductProfileRepository profiles,
			TaxClassService taxClasses, AuditService audit) {
		this.medicines = medicines;
		this.profiles = profiles;
		this.taxClasses = taxClasses;
		this.audit = audit;
	}

	/** A pack of a medicine: {@code factor} base units; sold whole unless {@code sellable} is false. */
	public record Pack(String unitCode, Integer factor, Boolean sellable) {
	}

	/** A medicine as a platform admin sends it. Without a status it is active, or keeps the one it has. */
	public record Change(String name, String genericName, String brand, String strength, String dosageForm,
			String manufacturer, String hsnCode, String drugSchedule, String composition, Boolean prescriptionRequired,
			String gtin, String status, String baseUnit, BigDecimal contentQuantity, String contentUnit,
			BigDecimal gstRate, Long taxClassId, List<Pack> packs) {
	}

	/**
	 * A medicine as both sides read it. {@code complete}: it has a base unit and a GST rate or class, so a pharmacy
	 * can add it as it is. {@code productId}: the product of the reader's branch that is linked to it, if any.
	 */
	public record View(Long id, String name, String genericName, String brand, String strength, String dosageForm,
			String manufacturer, String hsnCode, String drugSchedule, String composition, boolean prescriptionRequired,
			String gtin, String status, String baseUnit, BigDecimal contentQuantity, String contentUnit,
			BigDecimal gstRate, Long taxClassId, List<Pack> packs, boolean complete, Long productId) {
	}

	/** What happened to one line of a load: ADDED, SKIPPED (already in the list) or REFUSED, with the reason. */
	public record Loaded(int line, String name, String outcome, String message) {
	}

	/** A medicine once checked: everything it is saved with. */
	private record Checked(String name, String strength, String manufacturer, String hsn, String schedule,
			String composition, String gtin, String baseUnit, CatalogService.Content content,
			List<GlobalProductPack> packs) {

		String key() {
			return keyOf(name, strength, manufacturer);
		}
	}

	/** A line of a load after its check: what it is saved with, or why it is refused. */
	private record Line(Change in, Checked checked, String problem) {
	}

	/** The platform's list, one page at a time; {@code status} is ACTIVE or RETIRED, or null for both. */
	@Transactional(readOnly = true)
	public Page<View> page(String q, String status, ErpPaging.Request page) {
		String chosen = ErpPaging.choice("status", status, List.of(ACTIVE, RETIRED));
		return medicines.page(chosen == null ? List.of(ACTIVE, RETIRED) : List.of(chosen), text(q),
				ErpPaging.pageable(page, SEARCH, SORTS)).map(g -> view(g, null));
	}

	/** The active medicines a pharmacy's search finds, each with the branch's own product when it has one. */
	@Transactional(readOnly = true)
	public List<View> search(Integer businessId, Integer branchId, String q) {
		List<GlobalProduct> found = medicines.page(List.of(ACTIVE), text(q),
				PageRequest.of(0, SEARCH, Sort.by("name", "id"))).getContent();
		Map<Long, Long> own = ownProducts(businessId, branchId, found.stream().map(GlobalProduct::getId).toList());
		return found.stream().map(g -> view(g, own.get(g.getId()))).toList();
	}

	/** Active medicines by id, for a pharmacy that adds them; one that is missing or retired is a 404. */
	@Transactional(readOnly = true)
	public Map<Long, View> active(Integer businessId, Integer branchId, Collection<Long> ids) {
		Map<Long, Long> own = ownProducts(businessId, branchId, ids);
		Map<Long, View> out = medicines.findAllById(ids).stream().filter(g -> ACTIVE.equals(g.getStatus()))
				.collect(Collectors.toMap(GlobalProduct::getId, g -> view(g, own.get(g.getId()))));
		if (!out.keySet().containsAll(ids)) {
			throw ErpException.notFound("Medicine");
		}
		return out;
	}

	@Transactional
	public View save(Long id, Change in) {
		GlobalProduct g = id == null ? new GlobalProduct()
				: medicines.findById(id).orElseThrow(() -> ErpException.notFound("Medicine"));
		Checked k = check(in, activeClasses());
		String status = ErpPaging.choice("status", in.status(), List.of(ACTIVE, RETIRED));
		sameMedicine(k).stream().filter(x -> !x.getId().equals(id)).findFirst().ifPresent(x -> {
			throw ErpException.conflict("DUPLICATE_MEDICINE", k.name() + " is already in the list"
					+ (RETIRED.equals(x.getStatus()) ? ", retired" : ""));
		});
		apply(g, k, in);
		if (status != null) {
			g.setStatus(status);
		}
		g = medicines.saveAndFlush(g);
		audit.record("GlobalProduct", g.getId(), id == null ? "CREATE" : "UPDATE", null, Map.of("name", g.getName()));
		return view(g, null);
	}

	/**
	 * Adds many medicines. A line that is wrong, or already in the list, is reported and left out; the others are
	 * added. Nothing in the list is ever overwritten. With {@code check} nothing is saved.
	 */
	@Transactional
	public List<Loaded> load(List<Change> lines, boolean check) {
		if (lines == null || lines.isEmpty()) {
			throw ErpException.invalid("Send at least one medicine");
		}
		if (lines.size() > LOAD_LIMIT) {
			throw ErpException.invalid("Send at most " + LOAD_LIMIT + " medicines at a time");
		}
		Set<Long> classes = activeClasses();
		List<Line> checked = lines.stream().map(in -> line(in, classes)).toList();
		// asked once for the whole load: a file of lakhs of medicines comes in many loads
		Set<String> names = checked.stream().filter(l -> l.checked() != null).map(l -> lower(l.checked().name()))
				.collect(Collectors.toSet());
		Set<String> taken = names.isEmpty() ? new HashSet<>() : medicines.known(names).stream()
				.map(m -> keyOf(m.getName(), m.getStrength(), m.getManufacturer()))
				.collect(Collectors.toCollection(HashSet::new));
		List<Loaded> out = new ArrayList<>();
		int added = 0;
		for (int i = 0; i < checked.size(); i++) {
			Line l = checked.get(i);
			String name = l.in() == null ? null : l.in().name();
			if (l.checked() == null) {
				out.add(new Loaded(i + 1, name, "REFUSED", l.problem()));
			} else if (!taken.add(l.checked().key())) {
				out.add(new Loaded(i + 1, name, "SKIPPED", "Already in the list"));
			} else {
				if (!check) {
					GlobalProduct g = new GlobalProduct();
					apply(g, l.checked(), l.in());
					medicines.save(g);
				}
				added++;
				out.add(new Loaded(i + 1, l.checked().name(), "ADDED", null));
			}
		}
		if (!check && added > 0) {
			audit.record("GlobalProduct", "load", "CREATE", null, Map.of("added", added, "lines", lines.size()));
		}
		return out;
	}

	/**
	 * The tax classes a medicine may have, read once. A refused line must not ask the tax class service for its
	 * class: an error thrown there would roll back the whole load.
	 */
	private Set<Long> activeClasses() {
		return taxClasses.list().stream().filter(c -> c.taxClass().isActive()).map(c -> c.taxClass().getId())
				.collect(Collectors.toSet());
	}

	private static Line line(Change in, Set<Long> classes) {
		try {
			return in == null ? new Line(null, null, "The line is empty") : new Line(in, check(in, classes), null);
		} catch (ErpException e) {
			return new Line(in, null, e.getMessage());
		}
	}

	private static Checked check(Change in, Set<Long> classes) {
		String name = trimmed(in.name());
		if (name == null || name.length() > NAME) {
			throw ErpException.invalid("Name is required, up to " + NAME + " characters");
		}
		limit("Generic name", in.genericName(), 200);
		limit("Brand", in.brand(), 120);
		limit("Strength", in.strength(), 60);
		limit("Dosage form", in.dosageForm(), 60);
		limit("Manufacturer", in.manufacturer(), 160);
		limit("Composition", in.composition(), COMPOSITION);
		limit("Barcode", in.gtin(), 20);
		String hsn = trimmed(in.hsnCode());
		if (hsn != null && !NewProductService.HSN.matcher(hsn).matches()) {
			throw ErpException.invalid("HSN code must be 4, 6 or 8 digits");
		}
		String schedule;
		try {
			schedule = PharmacySchedules.normalize(in.drugSchedule());
		} catch (IllegalArgumentException e) {
			throw ErpException.invalid("Drug schedule must be one of " + String.join(", ", PharmacySchedules.CODES));
		}
		if (in.gstRate() != null && (in.gstRate().signum() < 0 || in.gstRate().compareTo(BigDecimal.valueOf(40)) > 0
				|| in.gstRate().stripTrailingZeros().scale() > 2)) {
			throw ErpException.invalid("GST rate must be a percentage from 0 to 40");
		}
		if (in.taxClassId() != null && !classes.contains(in.taxClassId())) {
			throw ErpException.invalid("This tax class does not exist or is switched off");
		}
		String baseUnit = trimmed(in.baseUnit()) == null ? null : CatalogService.requireBaseUnitCode(in.baseUnit());
		CatalogService.Content content = CatalogService.requireContent(in.contentQuantity(), in.contentUnit());
		return new Checked(name, trimmed(in.strength()), trimmed(in.manufacturer()), hsn, schedule,
				trimmed(in.composition()), trimmed(in.gtin()), baseUnit, content, packs(baseUnit, in.packs()));
	}

	private static List<GlobalProductPack> packs(String baseUnit, List<Pack> in) {
		List<GlobalProductPack> out = new ArrayList<>();
		if (in == null || in.isEmpty()) {
			return out;
		}
		if (baseUnit == null) {
			throw ErpException.invalid("Choose the base unit before its packs");
		}
		Set<String> codes = new HashSet<>();
		for (Pack p : in) {
			String code = CatalogService.requirePackCode(p == null ? null : trimmed(p.unitCode()));
			if (code.equals(baseUnit) || !codes.add(code)) {
				throw ErpException.invalid("Each unit is given once: " + code);
			}
			if (p.factor() == null || p.factor() < 2) {
				throw ErpException.invalid("A pack holds at least 2 " + baseUnit + ": " + code);
			}
			out.add(new GlobalProductPack(code, p.factor(), !Boolean.FALSE.equals(p.sellable())));
		}
		out.sort(java.util.Comparator.comparingInt(GlobalProductPack::getFactor));
		return out;
	}

	private List<GlobalProduct> sameMedicine(Checked k) {
		return medicines.same(lower(k.name()), lower(k.strength()), lower(k.manufacturer()));
	}

	private static void apply(GlobalProduct g, Checked k, Change in) {
		g.setName(k.name());
		g.setGenericName(trimmed(in.genericName()));
		g.setBrand(trimmed(in.brand()));
		g.setStrength(k.strength());
		g.setDosageForm(trimmed(in.dosageForm()));
		g.setManufacturer(k.manufacturer());
		g.setHsnCode(k.hsn());
		g.setDrugSchedule(k.schedule());
		g.setComposition(k.composition());
		g.setPrescriptionRequired(Boolean.TRUE.equals(in.prescriptionRequired()));
		g.setGtin(k.gtin());
		g.setBaseUnit(k.baseUnit());
		g.setContentQuantity(k.content().quantity());
		g.setContentUnit(k.content().unit());
		g.setGstRate(in.gstRate());
		g.setTaxClassId(in.taxClassId());
		g.replacePacks(k.packs());
	}

	/** The branch's product linked to each medicine; the oldest when there are several. */
	private Map<Long, Long> ownProducts(Integer businessId, Integer branchId, Collection<Long> ids) {
		return ids.isEmpty() ? Map.of()
				: profiles.findByBusinessIdAndStoreIdAndGlobalProductIdIn(businessId, branchId, ids).stream()
						.collect(Collectors.toMap(ProductProfile::getGlobalProductId, ProductProfile::getProductId, Math::min));
	}

	private static View view(GlobalProduct g, Long productId) {
		return new View(g.getId(), g.getName(), g.getGenericName(), g.getBrand(), g.getStrength(), g.getDosageForm(),
				g.getManufacturer(), g.getHsnCode(), g.getDrugSchedule(), g.getComposition(), g.isPrescriptionRequired(),
				g.getGtin(), g.getStatus(), g.getBaseUnit(), g.getContentQuantity(), g.getContentUnit(), g.getGstRate(),
				g.getTaxClassId(), g.getPacks().stream().map(p -> new Pack(p.getUnitCode(), p.getFactor(), p.isSellable()))
						.toList(), g.isComplete(), productId);
	}

	private static void limit(String field, String value, int max) {
		if (value != null && value.trim().length() > max) {
			throw ErpException.invalid(field + " is up to " + max + " characters");
		}
	}

	private static String keyOf(String name, String strength, String manufacturer) {
		return String.join("\n", lower(name), lower(strength), lower(manufacturer));
	}

	private static String lower(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT);
	}

	private static String text(String q) {
		return q == null ? "" : q.trim();
	}

	/** Trimmed, with single spaces, so "Dolo  650" and "Dolo 650" are one medicine; null when blank. */
	private static String trimmed(String s) {
		return s == null || s.isBlank() ? null : s.trim().replaceAll("\\s+", " ");
	}
}
