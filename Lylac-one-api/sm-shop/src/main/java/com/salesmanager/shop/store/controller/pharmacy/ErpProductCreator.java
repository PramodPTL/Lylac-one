package com.salesmanager.shop.store.controller.pharmacy;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.ProductCreator;
import com.lylac.erp.common.error.ErpException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.price.ProductPriceService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.catalog.product.price.ProductPrice;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.PersistableProductPrice;
import com.salesmanager.shop.model.catalog.product.ProductDescription;
import com.salesmanager.shop.model.catalog.product.pharmacy.PersistablePharmacyProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProductInventory;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.shop.store.controller.product.facade.ProductCommonFacade;

/**
 * Makes products for the ERP's product import (plan V9.5) and its "Add product" form through v1 product
 * management, so they are the same as one added on the product screen: priced, with no stock until batches
 * come in, and with pharmacy details saved the v1 way. Only a published one is on the online store.
 */
@Component
public class ErpProductCreator implements ProductCreator {

	private final ProductCommonFacade products;
	private final PharmacyProductFacade pharmacy;
	private final MerchantStoreService stores;
	private final LanguageService languages;
	private final ProductPriceService prices;

	public ErpProductCreator(ProductCommonFacade products, PharmacyProductFacade pharmacy, MerchantStoreService stores,
			LanguageService languages, ProductPriceService prices) {
		this.products = products;
		this.pharmacy = pharmacy;
		this.stores = stores;
		this.languages = languages;
		this.prices = prices;
	}

	@Override
	public Long create(Integer storeId, NewProduct in) {
		{
			MerchantStore store = stores.getById(storeId);
			Language language = store.getDefaultLanguage() != null ? store.getDefaultLanguage() : languages.defaultLanguage();
			PersistableProduct p = new PersistableProduct();
			p.setSku(in.sku());
			p.setAvailable(in.published());
			p.setVisible(in.published());
			p.setPrice(in.price());
			p.setQuantity(0);
			ProductDescription d = new ProductDescription();
			d.setLanguage(language.getCode());
			d.setName(in.name());
			p.setDescriptions(List.of(d));
			PersistableProductPrice price = new PersistableProductPrice();
			price.setDefaultPrice(true);
			price.setPrice(in.price());
			PersistableProductInventory inventory = new PersistableProductInventory();
			inventory.setSku(in.sku());
			inventory.setQuantity(0);
			inventory.setPrice(price);
			p.setInventory(inventory);
			ProductSpecification spec = new ProductSpecification();
			spec.setManufacturer("DEFAULT");
			p.setProductSpecifications(spec);
			Long id = products.saveProduct(store, p, language);
			PersistablePharmacyProduct details = new PersistablePharmacyProduct();
			details.setPrescriptionRequired(in.prescriptionRequired());
			details.setDrugSchedule(in.drugSchedule());
			details.setComposition(in.composition());
			details.setHsnCode(in.hsnCode());
			details.setGstRate(in.gstRate());
			pharmacy.save(store, id, details);
			return id;
		}
	}

	/** Changes only the default price of the store's product, the price the shop shows for one online unit. */
	@Override
	public void setShopPrice(Integer storeId, Long productId, BigDecimal price) {
		MerchantStore store = stores.getById(storeId);
		Product product = store == null ? null : products.getProduct(productId, store);
		if (product == null) {
			throw ErpException.notFound("Product");
		}
		try {
			for (ProductAvailability availability : product.getAvailabilities()) {
				for (ProductPrice p : availability.getPrices()) {
					if (p.isDefaultPrice()) {
						p.setProductPriceAmount(price);
						prices.update(p);
					}
				}
			}
		} catch (ServiceException e) {
			throw new IllegalStateException("The shop price could not be saved", e);
		}
	}
}
