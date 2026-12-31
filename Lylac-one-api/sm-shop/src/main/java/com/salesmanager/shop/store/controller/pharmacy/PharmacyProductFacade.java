package com.salesmanager.shop.store.controller.pharmacy;

import org.springframework.beans.factory.ObjectProvider;

import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.application.StoreProductGst;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacyProductService;
import com.salesmanager.core.business.services.catalog.product.pharmacy.PharmacySchedules;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.PharmacyProduct;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.pharmacy.PersistablePharmacyProduct;
import com.salesmanager.shop.model.catalog.product.pharmacy.ReadablePharmacyProduct;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/**
 * Pharmacy details of products (ADR 0021): the admin reads and saves them, and product reads
 * carry them as {@code pharmacy}.
 */
@Component
public class PharmacyProductFacade {

	private final PharmacyProductService pharmacyProductService;
	private final ProductService productService;
	/** GST rules for pharmacies on the ERP (GST fix plan phase 2): HSN required, tax class. */
	private final ObjectProvider<StoreProductGst> gst;
	private final SoldAsAttacher soldAs;

	public PharmacyProductFacade(PharmacyProductService pharmacyProductService, ProductService productService,
			ObjectProvider<StoreProductGst> gst, SoldAsAttacher soldAs) {
		this.soldAs = soldAs;
		this.pharmacyProductService = pharmacyProductService;
		this.productService = productService;
		this.gst = gst;
	}

	/** The details of a product of the store, or empty details with {@code saved} false when it has none. */
	public ReadablePharmacyProduct get(MerchantStore store, Long productId) {
		Product product = storeProduct(store, productId);
		ReadablePharmacyProduct readable = pharmacyProductService.get(product).map(PharmacyProductFacade::readable)
				.orElseGet(ReadablePharmacyProduct::new);
		readable.setProductId(product.getId());
		withTaxClass(store, readable);
		return readable;
	}

	/** Saves the details of a product of the store, replacing any it had. */
	public ReadablePharmacyProduct save(MerchantStore store, Long productId, PersistablePharmacyProduct details) {
		if (details == null) {
			throw new ServiceRuntimeException("400", "The pharmacy details are missing.");
		}
		Product product = storeProduct(store, productId);
		StoreProductGst rules = gst.getIfAvailable();
		try {
			if (rules != null) {
				rules.check(store, details.getHsnCode(), details.getGstRate(), details.getTaxClassId());
			}
			ReadablePharmacyProduct saved = readable(pharmacyProductService.save(product, details.isPrescriptionRequired(),
					details.getDrugSchedule(), details.getComposition(), details.getHsnCode(), details.getGstRate()));
			if (rules != null) {
				rules.apply(store, product.getId(), details.getTaxClassId(), details.getHsnCode());
			}
			withTaxClass(store, saved);
			return saved;
		} catch (ErpException e) {
			throw new ServiceRuntimeException(String.valueOf(e.getStatus().value()), e.getMessage());
		} catch (ServiceException e) {
			if (e.getExceptionType() == ServiceException.EXCEPTION_VALIDATION) {
				throw new ServiceRuntimeException("400", e.getMessage());
			}
			throw new ServiceRuntimeException("Could not save the pharmacy details", e);
		}
	}

	/** The drug schedule codes a product may carry. Provisional until the owner's legal advice. */
	public List<String> schedules() {
		return PharmacySchedules.CODES;
	}

	/** Sets {@code pharmacy} on one product read. Null is ignored. */
	public <T extends ReadableProduct> T attach(T product) {
		if (product != null) {
			attach(List.of(product));
		}
		return product;
	}

	/**
	 * Sets {@code pharmacy} on each product read that has details, with one query for the list, and {@code soldAs}
	 * on each with unit setup.
	 */
	public void attach(Collection<? extends ReadableProduct> products) {
		if (products == null || products.isEmpty()) {
			return;
		}
		List<Long> ids = products.stream().filter(Objects::nonNull).map(ReadableProduct::getId)
				.filter(Objects::nonNull).distinct().collect(Collectors.toList());
		Map<Long, PharmacyProduct> details = pharmacyProductService.forProducts(ids);
		// what the price and quantity are for (units plan, phase 5)
		soldAs.products(products);
		for (ReadableProduct product : products) {
			if (product != null && details.containsKey(product.getId())) {
				product.setPharmacy(readable(details.get(product.getId())));
			}
		}
	}

	private void withTaxClass(MerchantStore store, ReadablePharmacyProduct readable) {
		StoreProductGst rules = gst.getIfAvailable();
		if (rules != null && readable.getProductId() != null) {
			rules.current(store, readable.getProductId()).ifPresent(c -> {
				readable.setTaxClassId(c.taxClassId());
				readable.setTaxClassName(c.name());
			});
		}
	}

	private Product storeProduct(MerchantStore store, Long productId) {
		Product product = productId == null ? null : productService.getProductWithOnlyMerchantStoreById(productId);
		if (product == null || product.getMerchantStore() == null
				|| !Objects.equals(product.getMerchantStore().getId(), store.getId())) {
			// Another store's product reads as missing, so ids of other stores stay unknown.
			throw new ResourceNotFoundException("Product " + productId + " not found");
		}
		return product;
	}

	private static ReadablePharmacyProduct readable(PharmacyProduct details) {
		ReadablePharmacyProduct readable = new ReadablePharmacyProduct();
		readable.setProductId(details.getProduct().getId());
		readable.setSaved(true);
		readable.setPrescriptionRequired(details.isPrescriptionRequired());
		readable.setDrugSchedule(details.getDrugSchedule());
		readable.setComposition(details.getComposition());
		readable.setHsnCode(details.getHsnCode());
		readable.setGstRate(details.getGstRate());
		return readable;
	}
}
