package com.salesmanager.shop.model.storefront.delivery;

import java.util.ArrayList;
import java.util.List;

import com.salesmanager.shop.model.store.ReadableMerchantStoreDetails.DeliveryConfigDetails;
import com.salesmanager.shop.model.store.ReadableMerchantStoreDetails.DeliveryZoneDetails;

/**
 * A store's delivery settings as the admin sees them (ADR 0020), inactive zones included.
 * {@code deliveryConfig} is null while the store has no settings; checkout then offers no delivery
 * choice and adds no charge, as before delivery settings existed.
 */
public class ReadableStoreDeliverySettings {

	private DeliveryConfigDetails deliveryConfig;
	private List<DeliveryZoneDetails> deliveryZones = new ArrayList<>();

	public DeliveryConfigDetails getDeliveryConfig() {
		return deliveryConfig;
	}

	public void setDeliveryConfig(DeliveryConfigDetails deliveryConfig) {
		this.deliveryConfig = deliveryConfig;
	}

	public List<DeliveryZoneDetails> getDeliveryZones() {
		return deliveryZones;
	}

	public void setDeliveryZones(List<DeliveryZoneDetails> deliveryZones) {
		this.deliveryZones = deliveryZones;
	}
}
