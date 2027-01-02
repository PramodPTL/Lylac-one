package com.lylac.erp.catalog.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.infrastructure.ProductUnitRepository;
import com.lylac.erp.catalog.infrastructure.StoreProductQuery;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.TaxClassService;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacySchedules;

/**
 * Adds one product to the current branch from an ERP screen (Products, or a purchase bill). It is never
 * put on the online store by this: the pharmacy publishes it from the store admin.
 */
@Service
public class NewProductService {

	/** The product rules the import file shares. */
	public static final Pattern HSN = Pattern.compile("\\d{4}|\\d{6}|\\d{8}");
	public static final Pattern SKU = Pattern.compile("[A-Za-z0-9._\\-/]{1,64}");

	private static final int SIMILAR = 5;

	/** The most medicines added from the shared list at once. */
	public static final int PICKS = 100;

	private final CatalogService catalog;
	private final ObjectProvider<ProductCreator> creator;
	private final ProductUnitRepository units;
	private final StoreProductQuery products;
	private final AuditService audit;
	private final TaxClassService taxClasses;
	private final MedicineListService medicines;

	public NewProductService(CatalogService catalog, ObjectProvider<ProductCreator> creator, ProductUnitRepository units,
			StoreProductQuery products, AuditService audit, TaxClassService taxClasses, MedicineListService medicines) {
		this.medicines = medicines;
		this.taxClasses = taxClasses;
		this.catalog = catalog;
		this.creator = creator;
		this.units = units;
		this.products = products;
		this.audit = audit;
	}

	/**
	 * One pack of a new product: {@code unitCode} from the fixed list, holding {@code factor} base units or
	 * {@code contains} another unit of the product (the base unit or a pack in the same request), with its own
	 * barcode. A pack is sold unless {@code sellable} is false.
	 */
	public record PackInput(String unitCode, Integer factor, Contains contains, String barcode, Boolean sellable) {
	}

	/** What a pack holds: {@code quantity} of {@code unit}. */
	public record Contains(String unit, Integer quantity) {
	}

	/**
	 * {@code shopPrice} is the price of one online unit (ADR 0051), saved as typed: the strip when one is sold, else
	 * the smallest sold pack, else the base unit. {@code barcode} is the base unit's own; each pack has its own.
	 * {@code contentQuantity} and {@code contentUnit} say what one base unit contains (10 ML); loose sale is off
	 * unless {@code looseSaleAllowed} is true.
	 */
	public record Request(String sku, String name, BigDecimal shopPrice, String hsnCode, BigDecimal gstRate,
			Boolean prescriptionRequired, String drugSchedule, String composition, String baseUnit, List<PackInput> packs,
			Boolean looseSaleAllowed, BigDecimal contentQuantity, String contentUnit, Integer reorderLevel,
			String barcode, Long taxClassId) {

		/** A request without a tax class, as before GST fix plan phase 2. */
		public Request(String sku, String name, BigDecimal shopPrice, String hsnCode, BigDecimal gstRate,
				Boolean prescriptionRequired, String drugSchedule, String composition, String baseUnit,
				List<PackInput> packs, Boolean looseSaleAllowed, BigDecimal contentQuantity, String contentUnit,
				Integer reorderLevel, String barcode) {
			this(sku, name, shopPrice, hsnCode, gstRate, prescriptionRequired, drugSchedule, composition, baseUnit, packs,
					looseSaleAllowed, contentQuantity, contentUnit, reorderLevel, barcode, null);
		}
	}

	/** A medicine of the shared list, and the branch's own price of one online unit (ADR 0051). */
	public record Pick(Long globalProductId, BigDecimal shopPrice) {
	}

	/** A pack once its size is worked out. */
	private record Pack(String code, int factor, String barcode, boolean sellable) {
	}

	/** A request once checked: everything the product is saved with. */
	private record Checked(String sku, String name, BigDecimal shopPrice, String hsn, String schedule, String composition,
			String baseUnit, CatalogService.Content content, String barcode, List<Pack> packs) {
	}

	@Transactional
	public ProductInfo create(Request in) {
		return create(in, false);
	}

	/**
	 * Adds the product; {@code published} puts it on the online store at once, as an import does (V9.5). The form
	 * and the import share every rule (units plan, phase 5).
	 */
	@Transactional
	public ProductInfo create(Request in, boolean published) {
		ErpContext c = ErpContextHolder.current();
		ProductCreator make = creator.getIfAvailable();
		if (make == null) {
			throw ErpException.invalid("Products cannot be added in this installation");
		}
		Checked k = check(in);
		// the shop sells and prices whole packs (ADR 0051), and its price is kept as typed: a strip of 15 at 100.00
		// stays 100.00, where a 2-decimal tablet price times 15 made 100.05
		Long id = make.create(c.branchId(), new ProductCreator.NewProduct(k.sku(), k.name(), k.shopPrice(), k.hsn(),
				in.gstRate(), Boolean.TRUE.equals(in.prescriptionRequired()), k.schedule(), k.composition(), published));
		catalog.updateProfile(c.businessId(), id, k.baseUnit(), Boolean.TRUE.equals(in.looseSaleAllowed()),
				in.reorderLevel(), k.content().quantity(), k.content().unit(), false);
		if (k.barcode() != null) {
			catalog.addUnit(c.businessId(), id, k.baseUnit(), 1, k.barcode(), true);
		}
		for (Pack pack : k.packs()) {
			catalog.addUnit(c.businessId(), id, pack.code(), pack.factor(), pack.barcode(), pack.sellable(), k.shopPrice());
		}
		if (in.taxClassId() != null) {
			taxClasses.assign(c.businessId(), List.of(id), in.taxClassId(), k.hsn(), null);
		}
		audit.record("Product", id, "CREATE", null, Map.of("sku", k.sku(), "name", k.name()));
		return catalog.product(c.businessId(), id);
	}

	/**
	 * Makes a product of the branch from each chosen medicine of Lylac-One's list, and links it
	 * (docs/v2/medicine-list-plan.md, phase 3). Units, packs and GST are copied; schedule, prescription, composition
	 * and HSN follow the list from then on (D6). All of them are added, or none: an error names its medicine.
	 */
	@Transactional
	public List<ProductInfo> addFromList(List<Pick> picks) {
		if (picks == null || picks.isEmpty() || picks.size() > PICKS) {
			throw ErpException.invalid("Choose 1 to " + PICKS + " medicines at a time");
		}
		List<Long> ids = new ArrayList<>();
		for (Pick p : picks) {
			if (p == null || p.globalProductId() == null) {
				throw ErpException.invalid("Choose a medicine from the list");
			}
			ids.add(p.globalProductId());
		}
		if (new HashSet<>(ids).size() != ids.size()) {
			throw ErpException.invalid("Each medicine is chosen once");
		}
		ErpContext c = ErpContextHolder.current();
		Map<Long, MedicineListService.View> chosen = medicines.active(c.businessId(), c.branchId(), ids);
		List<ProductInfo> out = new ArrayList<>();
		for (Pick p : picks) {
			MedicineListService.View m = chosen.get(p.globalProductId());
			try {
				out.add(addFromList(c, m, p.shopPrice()));
			} catch (ErpException e) {
				throw new ErpException(e.getStatus(), e.getCode(), m.name() + ": " + e.getMessage(), e.getDetails());
			}
		}
		return out;
	}

	private ProductInfo addFromList(ErpContext c, MedicineListService.View m, BigDecimal shopPrice) {
		if (m.productId() != null) {
			throw ErpException.conflict("ALREADY_IN_BRANCH", "this branch already has it");
		}
		if (!m.complete()) {
			throw ErpException.conflict("MEDICINE_INCOMPLETE",
					"the list has no base unit or GST rate for it yet, so use Add product");
		}
		BigDecimal rate = m.taxClassId() == null ? m.gstRate()
				: taxClasses.rateOn(m.taxClassId(), LocalDate.now()).map(r -> r.getRate()).orElse(m.gstRate());
		List<MedicineListService.Pack> packs = m.packs();
		// the barcode is the one on the usual retail pack: the strip, else the smallest pack sold, else the unit itself
		String barcode = m.gtin() == null || units.findByBusinessIdAndBarcode(c.businessId(), m.gtin()).isPresent()
				? null : m.gtin();
		String retail = packs.stream().filter(p -> Boolean.TRUE.equals(p.sellable())).map(MedicineListService.Pack::unitCode)
				.filter("STRIP"::equals).findFirst().or(() -> packs.stream().filter(p -> Boolean.TRUE.equals(p.sellable()))
						.map(MedicineListService.Pack::unitCode).findFirst()).orElse(null);
		ProductInfo made = create(new Request(freeSku(c, m), m.name(), shopPrice, m.hsnCode(), rate,
				m.prescriptionRequired(), m.drugSchedule(), m.composition(), m.baseUnit(),
				packs.stream().map(p -> new PackInput(p.unitCode(), p.factor(), null,
						p.unitCode().equals(retail) ? barcode : null, p.sellable())).toList(),
				false, m.contentQuantity(), m.contentUnit(), 0, retail == null ? barcode : null, m.taxClassId()));
		return catalog.link(c.businessId(), made.productId(), m.id());
	}

	/** A code from the name, such as DOLO-650-TABLET; with the medicine's number when the branch already uses it. */
	private String freeSku(ErpContext c, MedicineListService.View m) {
		String code = m.name().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "-").replaceAll("^-|-$", "");
		code = (code.length() > 40 ? code.substring(0, 40) : code).replaceAll("-$", "");
		if (code.isEmpty() || catalog.bySku(c.businessId(), c.branchId(), code).isPresent()) {
			code = (code.isEmpty() ? "MEDICINE" : code) + "-" + m.id();
		}
		return code;
	}

	/**
	 * Checks a product without saving anything: every rule the form and the import share, the SKU and barcodes
	 * against the branch's products included. Throws the first problem found. Not a transaction of its own: an import's
	 * check calls it for each row inside its own, and a refused row must not mark that one for rollback.
	 */
	public void validate(Request in) {
		check(in);
	}

	private Checked check(Request in) {
		ErpContext c = ErpContextHolder.current();
		String sku = trimmed(in.sku());
		if (sku == null || !SKU.matcher(sku).matches()) {
			throw ErpException.invalid("SKU is required: letters, digits and . _ - / only, up to 64");
		}
		String name = trimmed(in.name());
		if (name == null || name.length() > 100) {
			throw ErpException.invalid("Name is required, up to 100 characters");
		}
		BigDecimal shopPrice = CatalogService.requireShopPrice(in.shopPrice());
		String hsn = trimmed(in.hsnCode());
		if (hsn != null && !HSN.matcher(hsn).matches()) {
			throw ErpException.invalid("HSN code must be 4, 6 or 8 digits");
		}
		// GST fix plan phase 2 (P2): a registered business gives the HSN code, and the product's rate comes from a
		// tax class; a rate typed on the product is a fallback of at most 40%
		if (hsn == null && taxClasses.registered(c.businessId())) {
			throw ErpException.invalid("HSN code is required: the business is registered for GST");
		}
		if (in.gstRate() != null && (in.gstRate().signum() < 0 || in.gstRate().compareTo(BigDecimal.valueOf(40)) > 0)) {
			throw ErpException.invalid("GST rate must be a percentage from 0 to 40");
		}
		if (in.taxClassId() != null && !taxClasses.requireClass(in.taxClassId()).isActive()) {
			throw ErpException.invalid("This tax class is switched off");
		}
		String schedule;
		try {
			schedule = PharmacySchedules.normalize(trimmed(in.drugSchedule()));
		} catch (IllegalArgumentException e) {
			throw ErpException.invalid("Drug schedule must be one of " + String.join(", ", PharmacySchedules.CODES));
		}
		String composition = trimmed(in.composition());
		if (composition != null && composition.length() > 500) {
			throw ErpException.invalid("Composition is up to 500 characters");
		}
		String baseUnit = CatalogService.requireBaseUnitCode(trimmed(in.baseUnit()) == null ? "UNIT" : in.baseUnit());
		CatalogService.Content content = CatalogService.requireContent(in.contentQuantity(), in.contentUnit());
		if (in.reorderLevel() != null && in.reorderLevel() < 0) {
			throw ErpException.invalid("Reorder level cannot be negative");
		}
		String barcode = barcode(trimmed(in.barcode()));
		List<Pack> packs = packs(baseUnit, in.packs() == null ? List.of() : in.packs());
		List<String> barcodes = new ArrayList<>();
		if (barcode != null) {
			barcodes.add(barcode);
		}
		packs.stream().map(Pack::barcode).filter(java.util.Objects::nonNull).forEach(barcodes::add);
		if (barcodes.size() != new java.util.HashSet<>(barcodes).size()) {
			throw ErpException.invalid("Each barcode belongs to one pack");
		}
		if (catalog.bySku(c.businessId(), c.branchId(), sku).isPresent()) {
			throw ErpException.conflict("DUPLICATE_SKU", "This branch already has a product with SKU " + sku);
		}
		if (barcodes.stream().anyMatch(b -> units.findByBusinessIdAndBarcode(c.businessId(), b).isPresent())) {
			throw ErpException.conflict("DUPLICATE_BARCODE", "Another pack already has this barcode");
		}
		return new Checked(sku, name, shopPrice, hsn, schedule, composition, baseUnit, content, barcode, packs);
	}

	/**
	 * Works out every pack's size before anything is saved, so a refused product leaves nothing behind. A pack
	 * may hold the base unit or another pack of the request, given in any order; smallest first.
	 */
	private static List<Pack> packs(String baseUnit, List<PackInput> in) {
		Map<String, Integer> factors = new java.util.HashMap<>();
		factors.put(baseUnit, 1);
		Map<String, PackInput> byCode = new java.util.LinkedHashMap<>();
		for (PackInput p : in) {
			if (p == null) {
				continue;
			}
			String code = CatalogService.requirePackCode(trimmed(p.unitCode()));
			if (code.equals(baseUnit)) {
				throw ErpException.conflict("UNIT_CLASH", code + " is the base unit, so a pack cannot have that name");
			}
			if (byCode.put(code, p) != null) {
				throw ErpException.invalid("Each pack is given once: " + code);
			}
			if ((p.factor() == null) == (p.contains() == null)) {
				throw ErpException.invalid("Give the size of " + code + " or what it holds");
			}
		}
		List<String> waiting = new ArrayList<>(byCode.keySet());
		while (!waiting.isEmpty()) {
			boolean progress = false;
			for (java.util.Iterator<String> it = waiting.iterator(); it.hasNext();) {
				String code = it.next();
				PackInput p = byCode.get(code);
				Integer factor = null;
				if (p.factor() != null) {
					factor = p.factor();
				} else {
					String of = trimmed(p.contains().unit()) == null ? null
							: p.contains().unit().trim().toUpperCase(Locale.ROOT);
					if (of == null || (!factors.containsKey(of) && !byCode.containsKey(of))) {
						throw ErpException.invalid(code + " holds " + p.contains().unit()
								+ ", which is neither the base unit nor another pack");
					}
					if (p.contains().quantity() == null || p.contains().quantity() < 1) {
						throw ErpException.invalid("Say how many " + of + " one " + code + " holds");
					}
					if (factors.containsKey(of)) {
						factor = PackAmounts.baseQuantity(factors.get(of), p.contains().quantity());
					}
				}
				if (factor != null) {
					if (factor < 2) {
						throw ErpException.invalid("A pack holds at least 2 " + baseUnit + ": " + code);
					}
					factors.put(code, factor);
					it.remove();
					progress = true;
				}
			}
			if (!progress) {
				throw ErpException.invalid("These packs hold each other: " + String.join(", ", waiting));
			}
		}
		return byCode.values().stream()
				.map(p -> {
					String code = p.unitCode().trim().toUpperCase(Locale.ROOT);
					return new Pack(code, factors.get(code), barcode(trimmed(p.barcode())), !Boolean.FALSE.equals(p.sellable()));
				})
				.sorted(java.util.Comparator.comparingInt(Pack::factor)).toList();
	}

	private static String barcode(String barcode) {
		if (barcode != null && barcode.length() > CatalogService.BARCODE_LENGTH) {
			throw ErpException.invalid("A barcode is up to " + CatalogService.BARCODE_LENGTH + " characters");
		}
		return barcode;
	}

	/** Products of the current branch a new one may repeat: nearly the same name, or the same barcode. */
	@Transactional(readOnly = true)
	public List<ProductChoice> similar(String name, String barcode) {
		ErpContext c = ErpContextHolder.current();
		return catalog.choices(c.businessId(), c.branchId(),
				products.similar(c.businessId(), c.branchId(), name, trimmed(barcode), SIMILAR));
	}

	private static String trimmed(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
