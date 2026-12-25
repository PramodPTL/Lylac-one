package com.salesmanager.core.business.services.storefront;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.storefront.pharmacy.PharmacyProductRepository;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacyProductService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.PharmacyProduct;

/**
 * May this product be promoted? (storefront plan §9.1, decision S1 (a), subject to legal advice.)
 *
 * <p>Only a product whose pharmacy details are saved as not needing a prescription, with no drug
 * schedule or the OTC schedule, may appear in a guarded row, behind a banner or under an offer. A
 * prescription product, a scheduled one (G, H, H1, X...) and one with no details saved may not. It
 * is still listed and searchable. A pharmacy's own selling price below MRP is not an offer and is
 * not touched.
 */
@Service
public class PromotionGuard {

  private static final String OTC = "OTC";

  private final PharmacyProductService pharmacyProducts;
  private final PharmacyProductRepository repository;

  public PromotionGuard(PharmacyProductService pharmacyProducts, PharmacyProductRepository repository) {
    this.pharmacyProducts = pharmacyProducts;
    this.repository = repository;
  }

  public static boolean isPromotable(PharmacyProduct details) {
    return details != null && isPromotable(details.isPrescriptionRequired(), details.getDrugSchedule());
  }

  /** The rule itself, for details saved for a product: no prescription, and no schedule or OTC. */
  public static boolean isPromotable(boolean prescriptionRequired, String drugSchedule) {
    return !prescriptionRequired && (StringUtils.isBlank(drugSchedule) || OTC.equalsIgnoreCase(drugSchedule.trim()));
  }

  /** The listed products that may be promoted. One query for the whole list. */
  @Transactional(readOnly = true)
  public Set<Long> promotable(Collection<Long> productIds) {
    Map<Long, PharmacyProduct> details = pharmacyProducts.forProducts(productIds);
    return details.entrySet().stream()
        .filter(entry -> isPromotable(entry.getValue()))
        .map(Map.Entry::getKey)
        .collect(Collectors.toSet());
  }

  /** How many of the store's products have no pharmacy details yet, so cannot be promoted. */
  @Transactional(readOnly = true)
  public long countUnclassified(MerchantStore store) {
    return repository.countUnclassified(store.getId());
  }
}
