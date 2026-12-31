package com.salesmanager.core.business.services.catalog.product.pharmacy;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.storefront.pharmacy.PharmacyProductRepository;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.storefront.PharmacyProduct;

/** Reads and saves a product's pharmacy details (ADR 0021). */
@Service
public class PharmacyProductService {

	private static final Pattern HSN = Pattern.compile("\\d{4}|\\d{6}|\\d{8}");
	private static final int COMPOSITION_MAX = 2000;

	private final PharmacyProductRepository repository;

	public PharmacyProductService(PharmacyProductRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public Optional<PharmacyProduct> get(Product product) {
		return repository.findByProductId(product.getId());
	}

	/** The details of each listed product that has them, by product id. One query for the list. */
	@Transactional(readOnly = true)
	public Map<Long, PharmacyProduct> forProducts(Collection<Long> productIds) {
		if (productIds == null || productIds.isEmpty()) {
			return Collections.emptyMap();
		}
		Map<Long, PharmacyProduct> byProduct = new HashMap<>();
		for (PharmacyProduct details : repository.findByProductIds(productIds)) {
			byProduct.put(details.getProduct().getId(), details);
		}
		return byProduct;
	}

	/**
	 * Saves the details of a product, replacing any it had. Blank texts are stored as null.
	 *
	 * @throws ServiceException with {@link ServiceException#EXCEPTION_VALIDATION} when a value is not allowed
	 */
	@Transactional
	public PharmacyProduct save(Product product, boolean prescriptionRequired, String drugSchedule,
			String composition, String hsnCode, BigDecimal gstRate) throws ServiceException {
		String schedule;
		try {
			schedule = PharmacySchedules.normalize(drugSchedule);
		} catch (IllegalArgumentException e) {
			throw invalid(e.getMessage());
		}
		String hsn = blankToNull(hsnCode);
		if (hsn != null && !HSN.matcher(hsn).matches()) {
			throw invalid("The HSN code must be 4, 6 or 8 digits.");
		}
		String text = blankToNull(composition);
		if (text != null && text.length() > COMPOSITION_MAX) {
			throw invalid("The composition can be at most " + COMPOSITION_MAX + " characters.");
		}
		// no GST rate is above 40% (GST fix plan P2); a pharmacy on the ERP chooses a tax class instead
		if (gstRate != null && (gstRate.signum() < 0 || gstRate.compareTo(BigDecimal.valueOf(40)) > 0
				|| gstRate.stripTrailingZeros().scale() > 2)) {
			throw invalid("The GST rate must be a percentage from 0 to 40, with at most two decimals.");
		}

		PharmacyProduct details = repository.findByProductId(product.getId()).orElseGet(PharmacyProduct::new);
		details.setProduct(product);
		details.setMerchantStore(product.getMerchantStore());
		details.setPrescriptionRequired(prescriptionRequired);
		details.setDrugSchedule(schedule);
		details.setComposition(text);
		details.setHsnCode(hsn);
		details.setGstRate(gstRate);
		return repository.save(details);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private static ServiceException invalid(String message) {
		return new ServiceException(ServiceException.EXCEPTION_VALIDATION, message);
	}
}
