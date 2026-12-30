package com.lylac.erp.catalog.application;

import java.math.BigDecimal;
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

	private static final Pattern UNIT = Pattern.compile("[A-Z0-9_]{1,20}");
	private static final int SIMILAR = 5;

	private final CatalogService catalog;
	private final ObjectProvider<ProductCreator> creator;
	private final ProductUnitRepository units;
	private final StoreProductQuery products;
	private final AuditService audit;
	private final TaxClassService taxClasses;

	public NewProductService(CatalogService catalog, ObjectProvider<ProductCreator> creator, ProductUnitRepository units,
			StoreProductQuery products, AuditService audit, TaxClassService taxClasses) {
		this.taxClasses = taxClasses;
		this.catalog = catalog;
		this.creator = creator;
		this.units = units;
		this.products = products;
		this.audit = audit;
	}

	/**
	 * {@code price} is for one base unit; the shop is given the price of a whole pack when there is one (ADR 0051).
	 * A pack ({@code packUnit} of {@code packSize} base units) is optional; the barcode belongs to the pack, or to
	 * the base unit when there is none.
	 */
	public record Request(String sku, String name, BigDecimal price, String hsnCode, BigDecimal gstRate,
			Boolean prescriptionRequired, String drugSchedule, String composition, String baseUnit, String packUnit,
			Integer packSize, String barcode, Long taxClassId) {

		/** A request without a tax class, as before GST fix plan phase 2. */
		public Request(String sku, String name, BigDecimal price, String hsnCode, BigDecimal gstRate,
				Boolean prescriptionRequired, String drugSchedule, String composition, String baseUnit, String packUnit,
				Integer packSize, String barcode) {
			this(sku, name, price, hsnCode, gstRate, prescriptionRequired, drugSchedule, composition, baseUnit, packUnit,
					packSize, barcode, null);
		}
	}

	@Transactional
	public ProductInfo create(Request in) {
		ErpContext c = ErpContextHolder.current();
		ProductCreator make = creator.getIfAvailable();
		if (make == null) {
			throw ErpException.invalid("Products cannot be added in this installation");
		}
		String sku = trimmed(in.sku());
		if (sku == null || !SKU.matcher(sku).matches()) {
			throw ErpException.invalid("SKU is required: letters, digits and . _ - / only, up to 64");
		}
		String name = trimmed(in.name());
		if (name == null || name.length() > 100) {
			throw ErpException.invalid("Name is required, up to 100 characters");
		}
		if (in.price() == null || in.price().signum() <= 0 || in.price().stripTrailingZeros().scale() > 2) {
			throw ErpException.invalid("Price must be more than 0, with at most 2 decimals");
		}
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
		String baseUnit = unit(in.baseUnit(), "UNIT");
		String packUnit = unit(in.packUnit(), null);
		if (packUnit != null && (in.packSize() == null || in.packSize() < 2 || packUnit.equals(baseUnit))) {
			throw ErpException.invalid("A pack needs its own unit and holds at least 2 " + baseUnit);
		}
		String barcode = trimmed(in.barcode());
		if (catalog.bySku(c.businessId(), c.branchId(), sku).isPresent()) {
			throw ErpException.conflict("DUPLICATE_SKU", "This branch already has a product with SKU " + sku);
		}
		if (barcode != null && units.findByBusinessIdAndBarcode(c.businessId(), barcode).isPresent()) {
			throw ErpException.conflict("DUPLICATE_BARCODE", "Another pack already has this barcode");
		}
		// the shop sells and prices whole packs (ADR 0051): 2.27 a tablet is 34.05 for a strip of 15
		BigDecimal shopPrice = packUnit == null ? in.price() : in.price().multiply(BigDecimal.valueOf(in.packSize()));
		Long id = make.create(c.branchId(), new ProductCreator.NewProduct(sku, name, shopPrice, hsn, in.gstRate(),
				Boolean.TRUE.equals(in.prescriptionRequired()), schedule, composition, false));
		catalog.updateProfile(c.businessId(), id, baseUnit, null, null, false);
		if (packUnit != null) {
			catalog.addUnit(c.businessId(), id, packUnit, in.packSize(), barcode, true);
		} else if (barcode != null) {
			catalog.addUnit(c.businessId(), id, baseUnit, 1, barcode, true);
		}
		if (in.taxClassId() != null) {
			taxClasses.assign(c.businessId(), List.of(id), in.taxClassId(), hsn, null);
		}
		audit.record("Product", id, "CREATE", null, Map.of("sku", sku, "name", name));
		return catalog.product(c.businessId(), id);
	}

	/** Products of the current branch a new one may repeat: nearly the same name, or the same barcode. */
	@Transactional(readOnly = true)
	public List<ProductChoice> similar(String name, String barcode) {
		ErpContext c = ErpContextHolder.current();
		return catalog.choices(c.businessId(), c.branchId(),
				products.similar(c.businessId(), c.branchId(), name, trimmed(barcode), SIMILAR));
	}

	private static String unit(String code, String otherwise) {
		String unit = trimmed(code);
		if (unit == null) {
			return otherwise;
		}
		unit = unit.toUpperCase(Locale.ROOT);
		if (!UNIT.matcher(unit).matches()) {
			throw ErpException.invalid("Unit code must be 1 to 20 letters, digits or _");
		}
		return unit;
	}

	private static String trimmed(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
