package com.salesmanager.shop.store.api.v1.store;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.storefront.settings.StorefrontSettings;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.controller.store.facade.StorefrontSettingsFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A store's theme, opening hours, home page sections, policies and social links for the admin's storefront screen. The full
 * store update ({@code PUT /private/store/{code}}) needs the whole store; this saves only these.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Storefront settings")
public class StorefrontSettingsApi {

	private static final List<String> GROUPS = List.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
			Constants.GROUP_ADMIN_RETAILER, Constants.ADMIN_STORE);

	private final StorefrontSettingsFacade storefrontSettingsFacade;
	private final MerchantStoreService merchantStoreService;
	private final AuthorizationUtils authorizationUtils;

	public StorefrontSettingsApi(StorefrontSettingsFacade storefrontSettingsFacade,
			MerchantStoreService merchantStoreService, AuthorizationUtils authorizationUtils) {
		this.storefrontSettingsFacade = storefrontSettingsFacade;
		this.merchantStoreService = merchantStoreService;
		this.authorizationUtils = authorizationUtils;
	}

	@GetMapping(value = "/private/store/{code}/storefront", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "The store's theme, opening hours, all home page sections, policies and social links")
	public StorefrontSettings get(@PathVariable String code) {
		return storefrontSettingsFacade.get(adminStore(code).getCode());
	}

	@PutMapping(value = "/private/store/{code}/storefront", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.OK)
	@Operation(summary = "Save the store's theme and replace its opening hours and home page sections; policies and social links are replaced when sent")
	public StorefrontSettings save(@PathVariable String code, @RequestBody StorefrontSettings settings) {
		String storeCode = adminStore(code).getCode();
		storefrontSettingsFacade.save(storeCode, settings);
		return storefrontSettingsFacade.get(storeCode);
	}

	private MerchantStore adminStore(String code) {
		String user = authorizationUtils.authenticatedUser();
		MerchantStore store;
		try {
			store = merchantStoreService.getByCode(code);
		} catch (ServiceException e) {
			store = null;
		}
		if (store == null) {
			throw new ResourceNotFoundException("Store " + code + " not found");
		}
		authorizationUtils.authorizeUser(user, GROUPS, store);
		return store;
	}
}
