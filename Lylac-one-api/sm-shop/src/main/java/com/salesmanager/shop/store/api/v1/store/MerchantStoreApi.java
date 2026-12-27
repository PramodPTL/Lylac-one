package com.salesmanager.shop.store.api.v1.store;

import org.apache.commons.lang3.StringUtils;
import com.salesmanager.shop.store.api.ListParams;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.google.common.collect.ImmutableMap;
import com.salesmanager.shop.utils.FileNameUtils;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.merchant.MerchantStoreCriteria;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.entity.EntityExists;
import com.salesmanager.shop.model.store.PersistableBrand;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.store.ReadableBrand;
import com.salesmanager.shop.model.store.ReadableMerchantStore;
import com.salesmanager.shop.model.store.ReadableMerchantStoreDetails;
import com.salesmanager.shop.model.store.ReadableMerchantStoreList;
import com.salesmanager.shop.model.store.ReadableSlugAvailability;
import com.salesmanager.shop.model.store.ReadableStoreStatistics;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.api.exception.ForbiddenException;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;
import com.salesmanager.shop.utils.ServiceRequestCriteriaBuilderUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Merchant and store management resource (Merchant - Store Management Api)")
public class MerchantStoreApi {

	private static final Logger LOGGER = LoggerFactory.getLogger(MerchantStoreApi.class);

	private static final Map<String, String> MAPPING_FIELDS = ImmutableMap.<String, String>builder()
			.put("name", "name").put("readableAudit.user", "auditSection.modifiedBy").build();

	@Inject
	private StoreFacade storeFacade;

	@Inject
	private UserFacade userFacade;

	@GetMapping(value = { "/merchant/store/{code}" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get merchant store")
	public ReadableMerchantStore store(@PathVariable String code,
			@RequestParam(value = "lang", required = false) String lang) {
		//return storeFacade.getByCode(code, lang);
		ReadableMerchantStore readable =  storeFacade.getByCode(code, lang);
		return readable;
	}

	@GetMapping(value = { "/store/slug/{slug}" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a merchant store by its web address name",
			description = "Public. Resolves the slug in /<store-slug> to the store's public data, including the store code used by every other API (ADR 0006).")
	public ReadableMerchantStore storeBySlug(@PathVariable String slug,
			@RequestParam(value = "lang", required = false) String lang) {
		return storeFacade.getBySlug(slug, lang);
	}

	@GetMapping(value = { "/merchant/store/{code}/details" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get public storefront details for a merchant store", description = "Returns storefront configuration and public store details. Payment credentials are excluded.")
	public ReadableMerchantStoreDetails storeDetails(
			@PathVariable String code,
			@RequestParam(value = "lang", required = false) String lang) {
		return storeFacade.getDetailsByCode(code, lang);
	}

	@GetMapping(value = { "/private/store/{code}" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get merchant store full details")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableMerchantStore storeFull(
			@PathVariable String code,
			@Parameter(hidden = true) Language language) {

		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}

		userFacade.authorizedGroup(authenticatedUser, Stream.of("SUPERADMIN", "ADMIN_RETAILER").collect(Collectors.toList()));
		validateUserPermission(authenticatedUser, code);
		return storeFacade.getFullByCode(code, language);
	}

	@GetMapping(value = { "/private/store/{code}/details" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get detailed merchant store storefront configuration", description = "Requires SUPERADMIN or ADMIN_RETAILER authorization. Payment credentials are excluded.")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableMerchantStoreDetails storeDetailsPrivate(
			@PathVariable String code,
			@Parameter(hidden = true) Language language) {
		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}

		userFacade.authorizedGroup(authenticatedUser,
				Stream.of("SUPERADMIN", "ADMIN_RETAILER").collect(Collectors.toList()));
		validateUserPermission(authenticatedUser, code);
		return storeFacade.getAdminDetailsByCode(code, language);
	}

	@GetMapping(value = { "/private/merchant/{code}/stores" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get retailer child stores", description = "Merchant (retailer) can have multiple stores")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableMerchantStoreList list(@PathVariable String code, @Parameter(hidden = true) Language language,
			@RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
			@RequestParam(value = "count", required = false, defaultValue = "10") Integer count) {

		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}

		userFacade.authorizedGroup(authenticatedUser, Stream.of("SUPERADMIN", "ADMIN_RETAILER").collect(Collectors.toList()));

		// ADMIN_RETAILER only sees its own retailer's stores
		validateUserPermission(authenticatedUser, code);

		return storeFacade.getChildStores(language, code, page, count);
	}

	@ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/private/stores" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get list of stores. Returns all retailers and stores. If superadmin everything is returned, else only retailer and child stores.")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableMerchantStoreList get(
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language,
			@RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
			@RequestParam(value = "count", required = false, defaultValue = "10") Integer count,
			HttpServletRequest request) {

		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}

		// requires superadmin, admin and admin retail to see all
		userFacade.authorizedGroup(authenticatedUser,
				Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN, Constants.GROUP_ADMIN_RETAILER)
						.collect(Collectors.toList()));

		MerchantStoreCriteria criteria = createMerchantStoreCriteria(request);
		
		if (userFacade.userInRoles(authenticatedUser, Arrays.asList(Constants.GROUP_SUPERADMIN))) {
			criteria.setStoreCode(null);
		} else {
			criteria.setStoreCode(merchantStore.getCode());
		}

		//return storeFacade.findAll(criteria, language, page, count);
		ReadableMerchantStoreList readable = storeFacade.findAll(criteria, language, page, count);
		return readable;
	}
	


	/**
	 * List of store names
	 * @param merchantStore
	 * @param request
	 * @return
	 */
	@ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/private/stores/names" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get list of store names. Returns all retailers and stores")
	public List<ReadableMerchantStore> list(
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language,
			@RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
			@RequestParam(value = "count", required = false, defaultValue = "10") Integer count,
			HttpServletRequest request
			) {
		
		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}

		// requires superadmin, admin and admin retail to see all
		userFacade.authorizedGroup(authenticatedUser,
				Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN, Constants.GROUP_ADMIN_RETAILER)
						.collect(Collectors.toList()));

		MerchantStoreCriteria criteria = createMerchantStoreCriteria(request);
		
		if (userFacade.userInRoles(authenticatedUser, Arrays.asList(Constants.GROUP_SUPERADMIN))) {
			criteria.setStoreCode(null);
		} else {
			criteria.setStoreCode(merchantStore.getCode());
		}

		ReadableMerchantStoreList list = storeFacade.findAll(criteria, language, page, count);
		return list.getData();

	}
	
	@ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/store/languages" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get list of store supported languages.")
	public List<Language> supportedLanguages(
			@Parameter(hidden = true) MerchantStore merchantStore,
			HttpServletRequest request) {

		return storeFacade.supportedLanguages(merchantStore);
	}

	@ResponseStatus(HttpStatus.OK)
	@PostMapping(value = { "/private/store" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Creates a new store")
	public void create(@Valid @RequestBody PersistableMerchantStore store) {
		
		
		String authenticatedUser = userFacade.authenticatedUser();
		if (authenticatedUser == null) {
			throw new UnauthorizedException();
		}
		
		// Only the platform admin opens pharmacies and their branch stores (owner's decision of
		// 2026-12-22, QA-BUG-013): a pharmacy owner cannot create stores, even child stores.
		userFacade.authorizedGroup(authenticatedUser, Stream.of("SUPERADMIN").collect(Collectors.toList()));

		// a new store never takes its id from the request (SEC-06)
		store.setId(0);
		storeFacade.create(store);
	}

	@ResponseStatus(HttpStatus.OK)
	@PutMapping(value = { "/private/store/{code}" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Updates a store")
	public void update(@PathVariable String code, @Valid @RequestBody PersistableMerchantStore store,
			HttpServletRequest request) {

		String userName = getUserFromRequest(request);
		validateUserPermission(userName, code);
		store.setCode(code);
		if (!isPlatformAdmin(userName)) {
			// A parent store widens who can reach this store's products, so only a platform
			// admin may change it or the retailer flag (SEC-07).
			store.setRetailer(Boolean.TRUE.equals(storeFacade.get(code).isRetailer()));
			store.setRetailerStore(null);
		}
		if (store.getSlug() != null && !store.getSlug().trim().equalsIgnoreCase(
				java.util.Objects.toString(storeFacade.get(code).getStoreSlug(), ""))) {
			// Changing a slug breaks every link to the store page, so only a platform admin may.
			try {
				userFacade.authorizedGroup(userName, Stream.of("SUPERADMIN").collect(Collectors.toList()));
			} catch (UnauthorizedException e) {
				throw new ForbiddenException("Only a platform admin can change a store's web address name");
			}
		}
		storeFacade.update(store);
	}

	private boolean isPlatformAdmin(String userName) {
		return userFacade.userInRoles(userName, Arrays.asList(Constants.GROUP_SUPERADMIN));
	}
	
	private String getUserFromRequest(HttpServletRequest request) {
		// user doing action must be attached to the store being modified
		Principal principal = request.getUserPrincipal();
		return principal.getName();
	}

	/**
	 * The caller must belong to the store (or to its parent retailer). SUPERADMIN
	 * passes for every store; see UserFacade#authorizedStore.
	 */
	private void validateUserPermission(String userName, String code) {
		// TODO reviewed Spring Security should be used
		if (!userFacade.authorizedStore(userName, code)) {
			throw new UnauthorizedException("User " + userName + " not authorized");
		}
	}

	@ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/private/store/{code}/marketing" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get store branding and marketing details")
	public ReadableBrand getStoreMarketing(@PathVariable String code, HttpServletRequest request) {
		String userName = getUserFromRequest(request);
		validateUserPermission(userName, code);
		return storeFacade.getBrand(code);
	}

	/**
	 * List child stores
	 * 
	 * @param code
	 * @param request
	 * @return
	 */
	@ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/private/merchant/{code}/children" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get child stores")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableMerchantStoreList children(@PathVariable String code, @Parameter(hidden = true) Language language,
			@RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
			@RequestParam(value = "count", required = false, defaultValue = "10") Integer count,
			HttpServletRequest request) {

		String userName = getUserFromRequest(request);
		validateUserPermission(userName, code);
		return storeFacade.getChildStores(language, code, page, count);

	}

	@Deprecated
	@ResponseStatus(HttpStatus.CREATED)
	@PostMapping(value = { "/private/store/{code}/marketing" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create or save store branding and marketing details")
	public void saveStoreMarketing(@PathVariable String code, @RequestBody PersistableBrand brand,
			HttpServletRequest request) {
		String userName = getUserFromRequest(request);
		validateUserPermission(userName, code);
		storeFacade.createBrand(code, brand);
	}

	@ResponseStatus(HttpStatus.CREATED)
	@PostMapping(value = { "/private/store/{code}/marketing/logo" })
	@Operation(summary = "Add store logo")
	public void addLogo(@PathVariable String code, @RequestParam("file") MultipartFile uploadfile,
			HttpServletRequest request) {

		// user doing action must be attached to the store being modified
		String userName = getUserFromRequest(request);

		validateUserPermission(userName, code);

		if (uploadfile.isEmpty()) {
			throw new RestApiException("Upload file is empty");
		}

		InputContentFile cmsContentImage = createInputContentFile(uploadfile);
		storeFacade.addStoreLogo(code, cmsContentImage);
	}

	private InputContentFile createInputContentFile(MultipartFile image) {

		InputContentFile cmsContentImage = null;

		try {

			InputStream input = new ByteArrayInputStream(image.getBytes());
			cmsContentImage = new InputContentFile();
			cmsContentImage.setFileName(FileNameUtils.requireSafeName(image.getOriginalFilename()));
			cmsContentImage.setMimeType(image.getContentType());
			cmsContentImage.setFileContentType(FileContentType.LOGO);
			cmsContentImage.setFile(input);

		} catch (IOException ioe) {
			throw new RestApiException(ioe);
		}

		return cmsContentImage;
	}

	@ResponseStatus(HttpStatus.OK)
	@DeleteMapping(value = { "/private/store/{code}/marketing/logo" })
	@Operation(summary = "Delete store logo")
	public void deleteStoreLogo(@PathVariable String code, HttpServletRequest request) {

		// user doing action must be attached to the store being modified
		String userName = getUserFromRequest(request);
		validateUserPermission(userName, code);

		// delete store logo
		storeFacade.deleteLogo(code);
	}

	@GetMapping(value = { "/private/store/slug/availability" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Says whether a store web address name (slug) can be used",
			description = "Applies the same rules as saving a store. 'code' names the store being edited, "
					+ "so its own slug counts as available.")
	public ReadableSlugAvailability slugAvailability(@RequestParam(value = "slug") String slug,
			@RequestParam(value = "code", required = false) String code) {
		userFacade.authorizedGroup(userFacade.authenticatedUser(),
				Arrays.asList(Constants.GROUP_SUPERADMIN, "ADMIN_RETAILER"));
		return storeFacade.slugAvailability(slug, code);
	}

	@GetMapping(value = { "/private/store/{code}/statistics" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Product, order and customer counts of one store")
	public ReadableStoreStatistics statistics(@PathVariable String code) {
		String userName = userFacade.authenticatedUser();
		userFacade.authorizedGroup(userName, Arrays.asList(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
				"ADMIN_RETAILER", Constants.GROUP_ADMIN_ORDER));
		validateUserPermission(userName, code);
		return storeFacade.statistics(code);
	}

	@ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/store/unique","/private/store/unique" }, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Check if store code already exists")
	public ResponseEntity<EntityExists> exists(@RequestParam(value = "code") String code) {
		boolean isStoreExist = storeFacade.existByCode(code);
		return new ResponseEntity<EntityExists>(new EntityExists(isStoreExist), HttpStatus.OK);
	}



	@ResponseStatus(HttpStatus.OK)
	@DeleteMapping(value = { "/private/store/{code}" })
	@Operation(summary = "Deletes a store")
	public void delete(@PathVariable String code, HttpServletRequest request) {
		String userName = getUserFromRequest(request);
		validateUserPermission(userName, code);
		userFacade.authorizedGroup(userName, Stream.of(Constants.GROUP_SUPERADMIN).collect(Collectors.toList()));
		storeFacade.delete(code);
	}

	
	private MerchantStoreCriteria createMerchantStoreCriteria(HttpServletRequest request) {
		try {
			return (MerchantStoreCriteria)ServiceRequestCriteriaBuilderUtils.buildRequestCriterias(new MerchantStoreCriteria(), MAPPING_FIELDS,
					request);
		} catch (Exception e) {
			throw new RestApiException("Error while binding request parameters");
		}

	}


    @ResponseStatus(HttpStatus.OK)
	@GetMapping(value = { "/nearbyStore"}, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Stores within 10 km of the given latitude and longitude, nearest first")
	@Parameters({ @Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
	public ReadableMerchantStoreList getNearByStore(@Parameter(hidden = true) MerchantStore merchantStore,
										 @Parameter(hidden = true) Language language,
										 @RequestParam(value = "page", required = false) Integer page,
										 @RequestParam(value = "count", required = false) Integer count,
										 @RequestParam(value = "q", required = false) String q,
										 @RequestParam(value = "sort", required = false) String sort,
										 @RequestParam(value = "longitude",  required = false) Double longitude,
										 @RequestParam(value = "latitude", required = false) Double latitude,
										 HttpServletRequest request){

		if (latitude == null || longitude == null || latitude < -90 || latitude > 90
				|| longitude < -180 || longitude > 180) {
			throw new RestApiException("400", "latitude (-90 to 90) and longitude (-180 to 180) are required");
		}
		ReadableMerchantStoreList readable = storeFacade.findNearByStore(longitude, latitude, language);
		// Lylac-One (ADR 0050): q keeps the stores whose name holds it; with count (1 to 200), one
		// page of them, nearest first, with the totals. Without count, every store in range as before.
		java.util.List<com.salesmanager.shop.model.store.ReadableMerchantStore> stores = readable.getData() == null
				? new java.util.ArrayList<>() : readable.getData();
		if (StringUtils.isNotBlank(q)) {
			String wanted = q.trim().toLowerCase(java.util.Locale.ROOT);
			stores = stores.stream().filter(s -> s.getName() != null
					&& s.getName().toLowerCase(java.util.Locale.ROOT).contains(wanted)).collect(java.util.stream.Collectors.toList());
		}
		// sort=name orders them by name; distance (the default) keeps the nearest first
		if (ListParams.sort(sort, NearbySort.class, NearbySort.DISTANCE) == NearbySort.NAME) {
			stores = new java.util.ArrayList<>(stores);
			stores.sort(java.util.Comparator.comparing(
					(com.salesmanager.shop.model.store.ReadableMerchantStore s) -> s.getName() == null ? "" : s.getName(),
					String.CASE_INSENSITIVE_ORDER).thenComparing(com.salesmanager.shop.model.store.ReadableMerchantStore::getCode,
					java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
		}
		readable.setRecordsTotal(stores.size());
		if (count != null) {
			int rows = ListParams.count(count, null, 10);
			readable.setTotalPages(ListParams.totalPages(stores.size(), rows));
			stores = ListParams.slice(stores, ListParams.page(page), rows, null);
		} else {
			readable.setTotalPages(stores.isEmpty() ? 0 : 1);
		}
		readable.setData(stores);
		readable.setNumber(stores.size());
		return readable;
	}

	/** The orders of the nearby pharmacies (ADR 0050). */
	public enum NearbySort { DISTANCE, NAME }



}
