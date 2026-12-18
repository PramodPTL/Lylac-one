package com.salesmanager.shop.store.api.v1.store;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.storefront.delivery.PersistableStoreDeliverySettings;
import com.salesmanager.shop.model.storefront.delivery.ReadableStoreDeliverySettings;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.controller.store.facade.StoreDeliverySettingsFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A store's delivery settings and zones for the admin's delivery screen (ADR 0020). The full store
 * update ({@code PUT /private/store/{code}}) needs the whole store; this saves only delivery.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Store delivery settings (ADR 0020)")
public class StoreDeliverySettingsApi {

	private static final List<String> GROUPS = Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
			Constants.GROUP_ADMIN_RETAILER, Constants.ADMIN_STORE).collect(Collectors.toList());

	private final StoreDeliverySettingsFacade deliverySettingsFacade;
	private final MerchantStoreService merchantStoreService;
	private final AuthorizationUtils authorizationUtils;

	public StoreDeliverySettingsApi(StoreDeliverySettingsFacade deliverySettingsFacade,
			MerchantStoreService merchantStoreService, AuthorizationUtils authorizationUtils) {
		this.deliverySettingsFacade = deliverySettingsFacade;
		this.merchantStoreService = merchantStoreService;
		this.authorizationUtils = authorizationUtils;
	}

	@GetMapping(value = "/private/store/{code}/delivery", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "The store's delivery settings and all its zones, inactive ones included")
	public ReadableStoreDeliverySettings get(@PathVariable String code,
			@Parameter(hidden = true) Language language) {
		MerchantStore store = adminStore(code);
		return deliverySettingsFacade.get(store, language);
	}

	@PutMapping(value = "/private/store/{code}/delivery", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.OK)
	@Operation(summary = "Save the store's delivery settings and replace its zones")
	public ReadableStoreDeliverySettings save(@PathVariable String code,
			@RequestBody PersistableStoreDeliverySettings settings, @Parameter(hidden = true) Language language) {
		MerchantStore store = adminStore(code);
		deliverySettingsFacade.save(store.getCode(), settings);
		return deliverySettingsFacade.get(store, language);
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
