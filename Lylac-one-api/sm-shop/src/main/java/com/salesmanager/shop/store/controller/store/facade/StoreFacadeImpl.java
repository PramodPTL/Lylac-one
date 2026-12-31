package com.salesmanager.shop.store.controller.store.facade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.Validate;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ConversionException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.manufacturer.ManufacturerService;
import com.salesmanager.core.business.services.catalog.product.stock.StockImportService;
import com.salesmanager.core.business.services.content.ContentService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.merchant.StoreStatistics;
import com.salesmanager.core.business.services.merchant.StoreStatisticsService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.system.MerchantConfigurationService;
import com.salesmanager.core.constants.MeasureUnit;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.catalog.product.manufacturer.ManufacturerDescription;
import com.salesmanager.core.model.common.GenericEntityList;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.merchant.MerchantStoreCriteria;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.system.MerchantConfiguration;
import com.salesmanager.core.model.system.MerchantConfigurationType;
import com.salesmanager.shop.model.content.ReadableImage;
import com.salesmanager.shop.model.store.MerchantConfigEntity;
import com.salesmanager.shop.model.store.PersistableBrand;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.store.ReadableBrand;
import com.salesmanager.shop.model.store.ReadableMerchantStore;
import com.salesmanager.shop.model.store.ReadableMerchantStoreDetails;
import com.salesmanager.shop.model.store.ReadableMerchantStoreList;
import com.salesmanager.shop.model.store.ReadableSlugAvailability;
import com.salesmanager.shop.model.store.ReadableStoreStatistics;
import com.salesmanager.shop.populator.store.PersistableMerchantStorePopulator;
import com.salesmanager.shop.populator.store.ReadableMerchantStorePopulator;
import com.salesmanager.shop.populator.store.ReadableMerchantStoreDetailsPopulator;
import com.salesmanager.shop.store.api.exception.ConversionRuntimeException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.core.business.utils.StoreSlugs;
import com.salesmanager.shop.utils.ImageFilePath;
import com.salesmanager.shop.utils.LanguageUtils;

@Service("storeFacade")
public class StoreFacadeImpl implements StoreFacade {

	@Inject
	private MerchantStoreService merchantStoreService;

	@Inject
	private MerchantConfigurationService merchantConfigurationService;

	@Inject
	private LanguageService languageService;

	@Inject
	private ContentService contentService;

	@Inject
	private PersistableMerchantStorePopulator persistableMerchantStorePopulator;

	@Inject
	@Qualifier("img")
	private ImageFilePath imageUtils;

	@Inject
	private LanguageUtils languageUtils;
	
	@Autowired
	private ReadableMerchantStorePopulator readableMerchantStorePopulator;

	@Autowired
	private ReadableMerchantStoreDetailsPopulator readableMerchantStoreDetailsPopulator;

	@Autowired
	private ManufacturerService manufacturerService;

	@Autowired
	private StockImportService stockImportService;

	@Autowired
	private StoreStatisticsService storeStatisticsService;

	private static final Logger LOG = LoggerFactory.getLogger(StoreFacadeImpl.class);

	@Override
	public MerchantStore getByCode(HttpServletRequest request) {
		String code = request.getParameter("store");
		if (StringUtils.isBlank(code)) {
			code = com.salesmanager.core.business.constants.Constants.DEFAULT_STORE;
		}
		return get(code);
	}

	@Override
	public MerchantStore get(String code) {
		try {
			MerchantStore store = merchantStoreService.getByCode(code);
			return store;
		} catch (ServiceException e) {
			LOG.error("Error while getting MerchantStore", e);
			throw new ServiceRuntimeException(e);
		}

	}

	@Override
	public ReadableMerchantStore getByCode(String code, String lang) {
		Language language = getLanguage(lang);
		return getByCode(code, language);
	}

	@Override
	public ReadableMerchantStore getBySlug(String slug, String lang) {
		String normalized = StoreSlugs.normalize(slug);
		MerchantStore store = normalized == null ? null : merchantStoreService.getByStoreSlug(normalized);
		if (store == null) {
			throw new ResourceNotFoundException("No store has the web address name [" + slug + "]");
		}
		return convertMerchantStoreToReadableMerchantStore(getLanguage(lang), store);
	}

	@Override
	public ReadableMerchantStore getFullByCode(String code, String lang) {
		Language language = getLanguage(lang);
		return getFullByCode(code, language);
	}

	private Language getLanguage(String lang) {
		return languageUtils.getServiceLanguage(lang);
	}

	@Override
	public ReadableMerchantStore getByCode(String code, Language language) {
		MerchantStore store = getMerchantStoreByCode(code);
		return convertMerchantStoreToReadableMerchantStore(language, store);
	}

	@Override
	public ReadableMerchantStore getFullByCode(String code, Language language) {
		MerchantStore store = getMerchantStoreByCode(code);
		return convertMerchantStoreToReadableMerchantStoreWithFullDetails(language, store);
	}

	@Override
	@Transactional(readOnly = true)
	public ReadableMerchantStoreDetails getDetailsByCode(String code, String lang) {
		return getDetailsByCode(code, getLanguage(lang));
	}

	@Override
	@Transactional(readOnly = true)
	public ReadableMerchantStoreDetails getDetailsByCode(String code, Language language) {
		return populateStoreDetails(code, language, false);
	}

	@Override
	@Transactional(readOnly = true)
	public ReadableMerchantStoreDetails getAdminDetailsByCode(String code, Language language) {
		return populateStoreDetails(code, language, true);
	}

	private ReadableMerchantStoreDetails populateStoreDetails(String code, Language language, boolean includeInactive) {
		MerchantStore store = getMerchantStoreByCode(code);
		ReadableMerchantStoreDetails details = new ReadableMerchantStoreDetails();
		try {
			readableMerchantStorePopulator.populate(store, details, store, language);
			readableMerchantStoreDetailsPopulator.populate(store, details, includeInactive);
			details.setLowStockThreshold(stockImportService.lowStockThreshold(store));
		} catch (ConversionException e) {
			throw new ConversionRuntimeException("Error while populating MerchantStore details " + e.getMessage());
		}
		return details;
	}

	@Override
	public boolean existByCode(String code) {
		try {
			return merchantStoreService.getByCode(code) != null;
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private ReadableMerchantStore convertMerchantStoreToReadableMerchantStore(Language language, MerchantStore store) {
		ReadableMerchantStore readable = new ReadableMerchantStore();

		/**
		 * Language is not important for this conversion using default language
		 */
		try {			
			readableMerchantStorePopulator.populate(store, readable, store, language);
		} catch (Exception e) {
			throw new ConversionRuntimeException("Error while populating MerchantStore " + e.getMessage());
		}
		return readable;
	}

	private ReadableMerchantStore convertMerchantStoreToReadableMerchantStoreWithFullDetails(Language language, MerchantStore store) {
		ReadableMerchantStore readable = new ReadableMerchantStore();


		/**
		 * Language is not important for this conversion using default language
		 */
		try {
			readableMerchantStorePopulator.populate(store, readable, store, language);
		} catch (Exception e) {
			throw new ConversionRuntimeException("Error while populating MerchantStore " + e.getMessage());
		}
		return readable;
	}

	private MerchantStore getMerchantStoreByCode(String code) {
		return Optional.ofNullable(get(code))
				.orElseThrow(() -> new ResourceNotFoundException("Merchant store code [" + code + "] not found"));
	}

	@Override
	@Transactional
	public void create(PersistableMerchantStore store) {

		Validate.notNull(store, "PersistableMerchantStore must not be null");
		Validate.notNull(store.getCode(), "PersistableMerchantStore.code must not be null");

		// check if store code exists
		MerchantStore storeForCheck = get(store.getCode());
		if (storeForCheck != null) {
			throw new ServiceRuntimeException("MerhantStore " + store.getCode() + " already exists");
		}

		String slug = store.getSlug() == null ? StoreSlugs.fromCode(store.getCode()) : checkedSlug(store.getSlug(), null);
		if (store.getSlug() == null && merchantStoreService.isStoreSlugTaken(slug, null)) {
			throw new ConflictException("The web address name '" + slug + "' made from the store code is already used; give the store a slug");
		}

		MerchantStore mStore = convertPersistableMerchantStoreToMerchantStore(store, languageService.defaultLanguage());
		mStore.setStoreSlug(slug);
		createMerchantStore(mStore);
		createDefaultManufacturer(mStore);

	}

	/** The product form requires a manufacturer, and a new store has none: seed the same one the DEFAULT store has. */
	private void createDefaultManufacturer(MerchantStore store) {
		try {
			Manufacturer manufacturer = new Manufacturer();
			manufacturer.setCode(Manufacturer.DEFAULT_MANUFACTURER);
			manufacturer.setMerchantStore(store);
			ManufacturerDescription description = new ManufacturerDescription();
			description.setLanguage(languageService.defaultLanguage());
			description.setName(Manufacturer.DEFAULT_MANUFACTURER);
			description.setDescription(Manufacturer.DEFAULT_MANUFACTURER);
			description.setManufacturer(manufacturer);
			manufacturer.getDescriptions().add(description);
			manufacturerService.create(manufacturer);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}


	@Override
	public ReadableSlugAvailability slugAvailability(String requested, String storeCode) {
		String slug = StoreSlugs.normalize(requested);
		String problem = StoreSlugs.problem(slug);
		if (problem == null) {
			MerchantStore own = storeCode == null ? null : get(storeCode);
			if (merchantStoreService.isStoreSlugTaken(slug, own == null ? null : own.getId())) {
				problem = "The web address name '" + slug + "' is already used by another store";
			}
		}
		return new ReadableSlugAvailability(slug, problem == null, problem);
	}

	@Override
	public ReadableStoreStatistics statistics(String storeCode) {
		MerchantStore store = get(storeCode);
		if (store == null) {
			throw new ResourceNotFoundException("Store " + storeCode + " does not exist");
		}
		StoreStatistics counts = storeStatisticsService.getByStore(store.getId());
		Map<String, Long> byStatus = new LinkedHashMap<>();
		counts.ordersByStatus().forEach((status, count) -> byStatus.put(status.name(), count));
		long orders = byStatus.values().stream().mapToLong(Long::longValue).sum();
		return new ReadableStoreStatistics(
				new ReadableStoreStatistics.Products(counts.products(), counts.listedProducts(),
						counts.outOfStockProducts()),
				new ReadableStoreStatistics.Orders(orders, byStatus), counts.customers());
	}

	/**
	 * Normalizes a requested slug and checks it: 400 when it breaks the rules, 409 when
	 * another store than {@code storeId} already has it.
	 */
	private String checkedSlug(String requested, Integer storeId) {
		String slug = StoreSlugs.normalize(requested);
		String problem = StoreSlugs.problem(slug);
		if (problem != null) {
			throw new RestApiException(problem);
		}
		if (merchantStoreService.isStoreSlugTaken(slug, storeId)) {
			throw new ConflictException("The web address name '" + slug + "' is already used by another store");
		}
		return slug;
	}

	private void createMerchantStore(MerchantStore mStore) {
		try {
			merchantStoreService.saveOrUpdate(mStore);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private MerchantStore convertPersistableMerchantStoreToMerchantStore(PersistableMerchantStore store,
			Language language) {
		MerchantStore mStore = new MerchantStore();

		// set default values
		mStore.setWeightunitcode(MeasureUnit.KG.name());
		mStore.setSeizeunitcode(MeasureUnit.IN.name());

		try {
			mStore = persistableMerchantStorePopulator.populate(store, mStore, language);
		} catch (ConversionException e) {
			throw new ConversionRuntimeException(e);
		}
		return mStore;
	}

	@Override
	public void update(PersistableMerchantStore store) {

		Validate.notNull(store);

		MerchantStore mStore = mergePersistableMerchantStoreToMerchantStore(store, store.getCode(),
				languageService.defaultLanguage());
		if (store.getSlug() != null) {
			mStore.setStoreSlug(checkedSlug(store.getSlug(), mStore.getId()));
		}

		updateMerchantStore(mStore);

	}

	private void updateMerchantStore(MerchantStore mStore) {
		try {
			merchantStoreService.update(mStore);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}

	}

	private MerchantStore mergePersistableMerchantStoreToMerchantStore(PersistableMerchantStore store, String code,
			Language language) {

		MerchantStore mStore = getMerchantStoreByCode(code);

		store.setId(mStore.getId());

		try {
			// Populate the stored store itself. The three-argument populate() builds a fresh
			// MerchantStore, which wiped every field the request did not carry on each save.
			mStore = persistableMerchantStorePopulator.populate(store, mStore, mStore, language);
		} catch (ConversionException e) {
			throw new ConversionRuntimeException(e);
		}
		return mStore;
	}

	@Override
	public ReadableMerchantStoreList getByCriteria(MerchantStoreCriteria criteria, Language lang) {
		return  getMerchantStoresByCriteria(criteria, lang);

	}



	private ReadableMerchantStoreList getMerchantStoresByCriteria(MerchantStoreCriteria criteria, Language language) {
		try {
			GenericEntityList<MerchantStore> stores =  Optional.ofNullable(merchantStoreService.getByCriteria(criteria))
					.orElseThrow(() -> new ResourceNotFoundException("Criteria did not match any store"));
			
			
			ReadableMerchantStoreList storeList = new ReadableMerchantStoreList();
			storeList.setData(
					(List<ReadableMerchantStore>) stores.getList().stream()
					.map(s -> convertMerchantStoreToReadableMerchantStore(language, s))
			        .collect(Collectors.toList())
					);
			storeList.setTotalPages(stores.getTotalPages());
			storeList.setRecordsTotal(stores.getTotalCount());
			storeList.setNumber(stores.getList().size());
			
			return storeList;
			
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}

	}

	@Override
	public void delete(String code) {

		if (MerchantStore.DEFAULT_STORE.equals(code.toUpperCase())) {
			throw new ServiceRuntimeException("Cannot remove default store");
		}

		MerchantStore mStore = getMerchantStoreByCode(code);

		try {
			merchantStoreService.delete(mStore);
		} catch (Exception e) {
			LOG.error("Error while deleting MerchantStore", e);
			throw new ServiceRuntimeException("Error while deleting MerchantStore " + e.getMessage());
		}

	}

	@Override
	public ReadableBrand getBrand(String code) {
		MerchantStore mStore = getMerchantStoreByCode(code);

		ReadableBrand readableBrand = new ReadableBrand();
		if (!StringUtils.isBlank(mStore.getStoreLogo())) {
			String imagePath = imageUtils.buildStoreLogoFilePath(mStore);
			ReadableImage image = createReadableImage(mStore.getStoreLogo(), imagePath);
			readableBrand.setLogo(image);
		}
		List<MerchantConfigEntity> merchantConfigTOs = getMerchantConfigEntities(mStore);
		readableBrand.getSocialNetworks().addAll(merchantConfigTOs);
		return readableBrand;
	}

	private List<MerchantConfigEntity> getMerchantConfigEntities(MerchantStore mStore) {
		List<MerchantConfiguration> configurations = getMergeConfigurationsByStore(MerchantConfigurationType.SOCIAL,
				mStore);

		return configurations.stream().map(config -> convertToMerchantConfigEntity(config))
				.collect(Collectors.toList());
	}

	private List<MerchantConfiguration> getMergeConfigurationsByStore(MerchantConfigurationType configurationType,
			MerchantStore mStore) {
		try {
			return merchantConfigurationService.listByType(configurationType, mStore);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error wile getting merchantConfigurations " + e.getMessage());
		}
	}

	private MerchantConfigEntity convertToMerchantConfigEntity(MerchantConfiguration config) {
		MerchantConfigEntity configTO = new MerchantConfigEntity();
		configTO.setId(config.getId());
		configTO.setKey(config.getKey());
		configTO.setType(config.getMerchantConfigurationType());
		configTO.setValue(config.getValue());
		configTO.setActive(config.getActive() != null ? config.getActive().booleanValue() : false);
		return configTO;
	}

	private MerchantConfiguration convertToMerchantConfiguration(MerchantConfigEntity config,
			MerchantConfigurationType configurationType) {
		MerchantConfiguration configTO = new MerchantConfiguration();
		configTO.setId(config.getId());
		configTO.setKey(config.getKey());
		configTO.setMerchantConfigurationType(configurationType);
		configTO.setValue(config.getValue());
		configTO.setActive(new Boolean(config.isActive()));
		return configTO;
	}

	private ReadableImage createReadableImage(String storeLogo, String imagePath) {
		ReadableImage image = new ReadableImage();
		image.setName(storeLogo);
		image.setPath(imagePath);
		return image;
	}

	@Override
	public void deleteLogo(String code) {
		MerchantStore store = getByCode(code);
		String image = store.getStoreLogo();
		store.setStoreLogo(null);

		try {
			updateMerchantStore(store);
			if (!StringUtils.isBlank(image)) {
				contentService.removeFile(store.getCode(), image);
			}
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e.getMessage());
		}
	}

	@Override
	public MerchantStore getByCode(String code) {
		return getMerchantStoreByCode(code);
	}

	@Override
	public void addStoreLogo(String code, InputContentFile cmsContentImage) {
		MerchantStore store = getByCode(code);
		// stored first: a refused file must not become the store's logo
		addLogoToStore(code, cmsContentImage);
		store.setStoreLogo(cmsContentImage.getFileName());
		saveMerchantStore(store);
	}

	private void addLogoToStore(String code, InputContentFile cmsContentImage) {
		try {
			contentService.addLogo(code, cmsContentImage);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	private void saveMerchantStore(MerchantStore store) {
		try {
			merchantStoreService.save(store);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}

	}

	@Override
	public void createBrand(String merchantStoreCode, PersistableBrand brand) {
		MerchantStore mStore = getMerchantStoreByCode(merchantStoreCode);

		List<MerchantConfigEntity> createdConfigs = brand.getSocialNetworks();

		List<MerchantConfiguration> configurations = createdConfigs.stream()
				.map(config -> convertToMerchantConfiguration(config, MerchantConfigurationType.SOCIAL))
				.collect(Collectors.toList());
		try {
			for (MerchantConfiguration mConfigs : configurations) {
				mConfigs.setMerchantStore(mStore);
				if (!StringUtils.isBlank(mConfigs.getValue())) {
					mConfigs.setMerchantConfigurationType(MerchantConfigurationType.SOCIAL);
					merchantConfigurationService.saveOrUpdate(mConfigs);
				} else {// remove if submited blank and exists
					MerchantConfiguration config = merchantConfigurationService
							.getMerchantConfiguration(mConfigs.getKey(), mStore);
					if (config != null) {
						merchantConfigurationService.delete(config);
					}
				}
			}
		} catch (ServiceException se) {
			throw new ServiceRuntimeException(se);
		}

	}

	@Override
	public ReadableMerchantStoreList getChildStores(Language language, String code, int page, int count) {
		try {

			// first check if store is retailer
			MerchantStore retailer = this.getByCode(code);
			if (retailer == null) {
				throw new ResourceNotFoundException("Merchant [" + code + "] not found");
			}

			if (retailer.isRetailer() == null || !retailer.isRetailer().booleanValue()) {
				throw new ResourceNotFoundException("Merchant [" + code + "] not a retailer");
			}

			
			Page<MerchantStore> children = merchantStoreService.listChildren(code, page, count);
			List<ReadableMerchantStore> readableStores = new ArrayList<ReadableMerchantStore>();
			ReadableMerchantStoreList readableList = new ReadableMerchantStoreList();
			if (!CollectionUtils.isEmpty(children.getContent())) {
				for (MerchantStore store : children)
					readableStores.add(convertMerchantStoreToReadableMerchantStore(language, store));
			}
			readableList.setData(readableStores);
			readableList.setRecordsFiltered(children.getSize());
			readableList.setTotalPages(children.getTotalPages());
			readableList.setRecordsTotal(children.getTotalElements());
			readableList.setNumber(children.getNumber());
			
			return readableList;
			
			
			
/*			List<MerchantStore> children = merchantStoreService.listChildren(code);
			List<ReadableMerchantStore> readableStores = new ArrayList<ReadableMerchantStore>();
			if (!CollectionUtils.isEmpty(children)) {
				for (MerchantStore store : children)
					readableStores.add(convertMerchantStoreToReadableMerchantStore(language, store));
			}
			return readableStores;*/
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}

	}

	@Override
	public ReadableMerchantStoreList findAll(MerchantStoreCriteria criteria, Language language, int page, int count) {
		
		try {
			Page<MerchantStore> stores = null;
			List<ReadableMerchantStore> readableStores = new ArrayList<ReadableMerchantStore>();
			ReadableMerchantStoreList readableList = new ReadableMerchantStoreList();
			
			Optional<String> code = Optional.ofNullable(criteria.getStoreCode());
			Optional<String> name = Optional.ofNullable(criteria.getName());
			if(code.isPresent()) {
				
				stores = merchantStoreService.listByGroup(name, code.get(), page, count);

			} else {
				if(criteria.isRetailers()) {
					stores = merchantStoreService.listAllRetailers(name, page, count);
				} else {
					stores = merchantStoreService.listAll(name, page, count);
				}
			}


			if (!CollectionUtils.isEmpty(stores.getContent())) {
				for (MerchantStore store : stores)
					readableStores.add(convertMerchantStoreToReadableMerchantStore(language, store));
			}
			readableList.setData(readableStores);
			readableList.setRecordsTotal(stores.getTotalElements());
			readableList.setTotalPages(stores.getTotalPages());
			readableList.setNumber(stores.getSize());
			readableList.setRecordsFiltered(stores.getSize());
						return readableList;

		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Error while finding all merchant", e);
		}


	}
	
	private ReadableMerchantStore convertStoreName(MerchantStore store) {
		ReadableMerchantStore convert = new ReadableMerchantStore();
		convert.setId(store.getId());
		convert.setCode(store.getCode());
		convert.setName(store.getStorename());
		return convert;
	}

	@Override
	public List<ReadableMerchantStore> getMerchantStoreNames(MerchantStoreCriteria criteria) {
		Validate.notNull(criteria, "MerchantStoreCriteria must not be null");
		
		try {
			
			List<ReadableMerchantStore> stores = null;
			Optional<String> code = Optional.ofNullable(criteria.getStoreCode());
			
			
			//TODO Pageable
			if(code.isPresent()) {
				
				stores = merchantStoreService.findAllStoreNames(code.get()).stream()
						.map(s -> convertStoreName(s))
						.collect(Collectors.toList());
			} else {
				stores = merchantStoreService.findAllStoreNames().stream()
						.map(s -> convertStoreName(s))
						.collect(Collectors.toList());
			}
			
			
			return stores;
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Exception while getting store name",e);
		}
		

	}



	@Override
	public List<Language> supportedLanguages(MerchantStore store) {
		
		Validate.notNull(store, "MerchantStore cannot be null");
		Validate.notNull(store.getClass(), "MerchantStore code cannot be null");
		
		if(!CollectionUtils.isEmpty(store.getLanguages())) {
			return store.getLanguages();
		}
		
		//refresh
		try {
			store = merchantStoreService.getByCode(store.getCode());
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("An exception occured when getting store [" + store.getCode() + "]");
		}
		
		if(store!=null) {
			return store.getLanguages();
		}
		
		return Collections.emptyList();
	}

	@Override
	public ReadableMerchantStoreList findNearByStore(Double longitude, Double latitude, Language language) {

		List<MerchantStore> stores = null;
		List<ReadableMerchantStore> readableStores = new ArrayList<ReadableMerchantStore>();
		ReadableMerchantStoreList readableList = new ReadableMerchantStoreList();

		stores = merchantStoreService.findNearByStore(longitude, latitude);


			for (MerchantStore store : stores)
				readableStores.add(convertMerchantStoreToReadableMerchantStore(language, store));

		readableList.setData(readableStores);

		return readableList;

	}

}