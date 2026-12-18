package com.salesmanager.shop.populator.store;

import java.util.HashSet;
import java.util.List;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.StoreDeliveryConfig;
import com.salesmanager.core.model.storefront.StoreDeliveryZone;
import com.salesmanager.shop.model.storefront.delivery.PersistableStoreDeliveryConfig;
import com.salesmanager.shop.model.storefront.delivery.PersistableStoreDeliveryZone;

/**
 * Copies delivery settings onto a store (ADR 0020), for the store update and the delivery
 * settings API.
 *
 * <p>Both change the store's existing rows. Replacing them broke a second save: the store has one
 * settings row (a unique key on the store), and Hibernate inserted the new row before it deleted the
 * old one. The zone set is cleared and refilled in place, because a delete-orphan collection must
 * stay the same collection.
 */
public final class StoreDeliveryMapping {

	private StoreDeliveryMapping() {
	}

	/** Sets the store's delivery settings, changing its existing row when it has one. */
	public static void applyConfig(MerchantStore target, PersistableStoreDeliveryConfig source) {
		StoreDeliveryConfig config = target.getDeliveryConfig() != null ? target.getDeliveryConfig()
				: new StoreDeliveryConfig();
		config.setDeliveryEnabled(source.isDeliveryEnabled());
		config.setDeliveryRadiusKm(source.getDeliveryRadiusKm());
		config.setMinimumOrderAmount(source.getMinimumOrderAmount());
		config.setDeliveryCharge(source.getDeliveryCharge());
		config.setFreeDeliveryAbove(source.getFreeDeliveryAbove());
		config.setEstimatedDeliveryMin(source.getEstimatedDeliveryMin());
		config.setEstimatedDeliveryMax(source.getEstimatedDeliveryMax());
		config.setSameDayDelivery(source.isSameDayDelivery());
		config.setExpressDelivery(source.isExpressDelivery());
		config.setPickupEnabled(source.isPickupEnabled());
		target.setDeliveryConfig(config);
	}

	/** Replaces the store's delivery zones with these. */
	public static void applyZones(MerchantStore target, List<PersistableStoreDeliveryZone> source) {
		if (target.getDeliveryZones() == null) {
			target.setDeliveryZones(new HashSet<>());
		}
		target.getDeliveryZones().clear();
		for (PersistableStoreDeliveryZone zoneSource : source) {
			StoreDeliveryZone zone = new StoreDeliveryZone();
			zone.setZoneName(zoneSource.getZoneName());
			zone.setPostalCode(zoneSource.getPostalCode());
			zone.setDeliveryCharge(zoneSource.getDeliveryCharge());
			zone.setMinimumOrderAmount(zoneSource.getMinimumOrderAmount());
			zone.setFreeDeliveryAbove(zoneSource.getFreeDeliveryAbove());
			zone.setEstimatedDeliveryMin(zoneSource.getEstimatedDeliveryMin());
			zone.setEstimatedDeliveryMax(zoneSource.getEstimatedDeliveryMax());
			zone.setActive(zoneSource.isActive());
			zone.setMerchantStore(target);
			target.getDeliveryZones().add(zone);
		}
	}
}
