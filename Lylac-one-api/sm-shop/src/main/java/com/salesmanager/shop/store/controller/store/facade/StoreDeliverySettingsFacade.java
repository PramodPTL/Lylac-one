package com.salesmanager.shop.store.controller.store.facade;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.store.ReadableMerchantStoreDetails;
import com.salesmanager.shop.model.storefront.delivery.PersistableStoreDeliveryConfig;
import com.salesmanager.shop.model.storefront.delivery.PersistableStoreDeliverySettings;
import com.salesmanager.shop.model.storefront.delivery.PersistableStoreDeliveryZone;
import com.salesmanager.shop.model.storefront.delivery.ReadableStoreDeliverySettings;
import com.salesmanager.shop.populator.store.StoreDeliveryMapping;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/** Reads and saves a store's delivery settings and zones for the admin (ADR 0020). */
@Component
public class StoreDeliverySettingsFacade {

	private static final int ZONE_NAME_MAX = 150;
	private static final int POSTAL_CODE_MAX = 15;
	private static final int ZONES_MAX = 500;

	private final StoreFacade storeFacade;
	private final MerchantStoreService merchantStoreService;

	public StoreDeliverySettingsFacade(StoreFacade storeFacade, MerchantStoreService merchantStoreService) {
		this.storeFacade = storeFacade;
		this.merchantStoreService = merchantStoreService;
	}

	/** The store's settings, with inactive zones. */
	public ReadableStoreDeliverySettings get(MerchantStore store, Language language) {
		ReadableMerchantStoreDetails details = storeFacade.getAdminDetailsByCode(store.getCode(), language);
		ReadableStoreDeliverySettings settings = new ReadableStoreDeliverySettings();
		settings.setDeliveryConfig(details.getDeliveryConfig());
		if (details.getDeliveryZones() != null) {
			settings.setDeliveryZones(details.getDeliveryZones());
		}
		return settings;
	}

	/**
	 * Saves the store's settings and replaces its zones. Answers 400 with the first problem found,
	 * and saves nothing then.
	 */
	@Transactional
	public void save(String storeCode, PersistableStoreDeliverySettings settings) {
		if (settings == null || settings.getDeliveryConfig() == null) {
			throw invalid("Send the delivery settings.");
		}
		List<PersistableStoreDeliveryZone> zones = settings.getDeliveryZones() == null ? new ArrayList<>()
				: settings.getDeliveryZones();
		check(settings.getDeliveryConfig());
		check(zones);

		try {
			MerchantStore store = merchantStoreService.getByCode(storeCode);
			StoreDeliveryMapping.applyConfig(store, settings.getDeliveryConfig());
			StoreDeliveryMapping.applyZones(store, zones);
			merchantStoreService.update(store);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Could not save the delivery settings", e);
		}
	}

	private static void check(PersistableStoreDeliveryConfig config) {
		amount(config.getDeliveryCharge(), "The delivery charge");
		amount(config.getMinimumOrderAmount(), "The minimum order");
		amount(config.getFreeDeliveryAbove(), "The free delivery amount");
		amount(config.getDeliveryRadiusKm(), "The delivery radius");
		minutes(config.getEstimatedDeliveryMin(), config.getEstimatedDeliveryMax(), "The delivery time");
	}

	private static void check(List<PersistableStoreDeliveryZone> zones) {
		if (zones.size() > ZONES_MAX) {
			throw invalid("A store can have at most " + ZONES_MAX + " delivery zones.");
		}
		Set<String> postalCodes = new HashSet<>();
		for (PersistableStoreDeliveryZone zone : zones) {
			if (zone == null) {
				throw invalid("A delivery zone is empty.");
			}
			String name = zone.getZoneName() == null ? "" : zone.getZoneName().trim();
			if (name.isEmpty() || name.length() > ZONE_NAME_MAX) {
				throw invalid("Each delivery zone needs a name of at most " + ZONE_NAME_MAX + " characters.");
			}
			String postalCode = zone.getPostalCode() == null ? "" : zone.getPostalCode().replaceAll("\\s+", "")
					.toUpperCase(Locale.ROOT);
			if (postalCode.isEmpty() || postalCode.length() > POSTAL_CODE_MAX) {
				throw invalid("The zone " + name + " needs a PIN code of at most " + POSTAL_CODE_MAX + " characters.");
			}
			if (!postalCodes.add(postalCode)) {
				throw invalid("The PIN code " + postalCode + " is in more than one zone.");
			}
			zone.setZoneName(name);
			zone.setPostalCode(postalCode);
			amount(zone.getDeliveryCharge(), "The delivery charge of " + name);
			amount(zone.getMinimumOrderAmount(), "The minimum order of " + name);
			amount(zone.getFreeDeliveryAbove(), "The free delivery amount of " + name);
			minutes(zone.getEstimatedDeliveryMin(), zone.getEstimatedDeliveryMax(), "The delivery time of " + name);
		}
	}

	private static void amount(BigDecimal value, String label) {
		if (value != null && (value.signum() < 0 || value.stripTrailingZeros().scale() > 2
				|| value.compareTo(new BigDecimal("9999999")) > 0)) {
			throw invalid(label + " must be 0 or more, with at most two decimals.");
		}
	}

	private static void minutes(Integer min, Integer max, String label) {
		if ((min != null && min < 0) || (max != null && max < 0)) {
			throw invalid(label + " must be 0 minutes or more.");
		}
		if (min != null && max != null && min > max) {
			throw invalid(label + ": the shortest time is longer than the longest.");
		}
	}

	private static ServiceRuntimeException invalid(String message) {
		return new ServiceRuntimeException("400", message);
	}
}
