package com.salesmanager.shop.store.facade.saved;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.customer.CustomerSavedProductService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerSavedProduct;
import com.salesmanager.core.model.customer.CustomerSavedProduct.ListType;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.mapper.catalog.product.ReadableProductMapper;
import com.salesmanager.shop.model.customer.saved.ReadableSavedProduct;
import com.salesmanager.shop.model.customer.saved.SavedProductImport;
import com.salesmanager.shop.model.customer.saved.SavedProductImportResult;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.facade.product.ProductVisibility;

/**
 * Saved products on the customer's account (ADR 0042, customer frontend Phase 2a). A product can be
 * saved only from its own store while that store is visible and the product published; on the way
 * out a product the pharmacy no longer offers is shown as not available, and a store that is
 * hidden is left out.
 */
@Service
public class SavedProductFacade {

	private static final Logger LOGGER = LoggerFactory.getLogger(SavedProductFacade.class);

	public static final int MAX_IMPORT = CustomerSavedProductService.MAX_PER_LIST;

	private final CustomerSavedProductService saved;
	private final ProductService products;
	private final MerchantStoreService stores;
	private final ReadableProductMapper productMapper;

	public SavedProductFacade(CustomerSavedProductService saved, ProductService products, MerchantStoreService stores,
			ReadableProductMapper productMapper) {
		this.saved = saved;
		this.products = products;
		this.stores = stores;
		this.productMapper = productMapper;
	}

	public static ListType listType(String value) {
		try {
			return ListType.valueOf(StringUtils.upperCase(StringUtils.trimToEmpty(value)));
		} catch (IllegalArgumentException e) {
			throw new RestApiException("The list must be WISHLIST or SAVED_FOR_LATER");
		}
	}

	/** The customer's list, newest first; {@code pharmacy} narrows it to one store's products. */
	public List<ReadableSavedProduct> list(Customer customer, ListType list, String pharmacy, Language language) {
		Map<Integer, Optional<MerchantStore>> storeCache = new HashMap<>();
		List<ReadableSavedProduct> result = new ArrayList<>();
		Date now = new Date();
		for (CustomerSavedProduct row : saved.list(customer.getId(), list)) {
			Optional<MerchantStore> store = storeCache.computeIfAbsent(row.getMerchantId(), this::visibleStore);
			if (store.isEmpty()) {
				continue;
			}
			if (StringUtils.isNotBlank(pharmacy) && !store.get().getCode().equalsIgnoreCase(pharmacy.trim())) {
				continue;
			}
			Product product = products.findOne(row.getProductId(), store.get());
			if (product == null) {
				// gone (the database removes the row with the product; H2 tests do not)
				saved.remove(customer.getId(), list, row.getProductId());
				continue;
			}
			result.add(readable(row, product, store.get(), language, ProductVisibility.isPublishedIn(product, store.get(), now)));
		}
		return result;
	}

	/** Saves a product of {@code storeCode}; true when it was added, false when it was already there. */
	public boolean save(Customer customer, ListType list, Long productId, String storeCode, Integer quantity) {
		MerchantStore store = visibleStore(storeCode).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
		Product product = products.findOne(productId, store);
		if (product == null || !ProductVisibility.isPublishedIn(product, store, new Date())) {
			throw new ResourceNotFoundException("Product not found");
		}
		int qty = quantity == null ? 1 : quantity;
		if (qty < 1 || qty > 999) {
			throw new RestApiException("The quantity must be between 1 and 999");
		}
		try {
			return saved.save(customer.getId(), list, product.getId(), store.getId(), product.getSku(), qty);
		} catch (CustomerSavedProductService.ListFull e) {
			throw new ConflictException(e.getMessage());
		}
	}

	public void remove(Customer customer, ListType list, Long productId) {
		saved.remove(customer.getId(), list, productId);
	}

	/** The device list, once, at sign-in; products that cannot be saved are counted, not refused. */
	public SavedProductImportResult importList(Customer customer, SavedProductImport body) {
		if (body == null || body.getItems() == null) {
			throw new RestApiException("Nothing to import");
		}
		ListType list = listType(body.getList());
		if (body.getItems().size() > MAX_IMPORT) {
			throw new RestApiException("At most " + MAX_IMPORT + " products can be imported at once");
		}
		SavedProductImportResult result = new SavedProductImportResult();
		for (SavedProductImport.Item item : body.getItems()) {
			if (item == null || item.getProductId() == null || StringUtils.isBlank(item.getStoreCode())) {
				result.setSkipped(result.getSkipped() + 1);
				continue;
			}
			try {
				boolean added = save(customer, list, item.getProductId(), item.getStoreCode(),
						item.getQuantity() == null ? 1 : Math.max(1, Math.min(999, item.getQuantity())));
				if (added) {
					result.setAdded(result.getAdded() + 1);
				} else {
					result.setAlreadySaved(result.getAlreadySaved() + 1);
				}
			} catch (ResourceNotFoundException | ConflictException | RestApiException e) {
				result.setSkipped(result.getSkipped() + 1);
			}
		}
		return result;
	}

	private Optional<MerchantStore> visibleStore(Integer merchantId) {
		try {
			MerchantStore store = stores.getById(merchantId);
			return store != null && StoreAvailability.of(store).isPresent() ? Optional.of(store) : Optional.empty();
		} catch (RuntimeException e) {
			LOGGER.debug("Store {} not readable", merchantId, e);
			return Optional.empty();
		}
	}

	private Optional<MerchantStore> visibleStore(String code) {
		if (StringUtils.isBlank(code)) {
			return Optional.empty();
		}
		try {
			MerchantStore store = stores.getByCode(code.trim());
			return store != null && StoreAvailability.of(store).isPresent() ? Optional.of(store) : Optional.empty();
		} catch (ServiceException e) {
			return Optional.empty();
		}
	}

	private ReadableSavedProduct readable(CustomerSavedProduct row, Product product, MerchantStore store, Language language,
			boolean published) {
		ReadableSavedProduct r = new ReadableSavedProduct();
		r.setProductId(row.getProductId());
		r.setSku(row.getSku());
		r.setList(row.getListType().name());
		r.setQuantity(row.getQuantity());
		r.setSavedAt(row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
		r.setStoreCode(store.getCode());
		r.setStoreName(store.getStorename());
		r.setStoreSlug(store.getStoreSlug());
		r.setAvailable(published);
		r.setName(name(product, language));
		if (published) {
			Language lang = language != null ? language : store.getDefaultLanguage();
			r.setProduct(productMapper.convert(product, store, lang));
		}
		return r;
	}

	private static String name(Product product, Language language) {
		if (product.getDescriptions() == null) {
			return product.getSku();
		}
		ProductDescription any = null;
		for (ProductDescription d : product.getDescriptions()) {
			if (any == null) {
				any = d;
			}
			if (language != null && d.getLanguage() != null && language.getId().equals(d.getLanguage().getId())) {
				return d.getName();
			}
		}
		return any != null ? any.getName() : product.getSku();
	}
}
