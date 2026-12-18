package com.salesmanager.shop.model.storefront.delivery;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * A store's delivery settings as the admin saves them (ADR 0020): the store-wide settings and its
 * delivery zones. The zones replace the store's zones; an empty list removes them all.
 */
public class PersistableStoreDeliverySettings implements Serializable {

	private static final long serialVersionUID = 1L;

	private PersistableStoreDeliveryConfig deliveryConfig;
	private List<PersistableStoreDeliveryZone> deliveryZones = new ArrayList<>();

	public PersistableStoreDeliveryConfig getDeliveryConfig() {
		return deliveryConfig;
	}

	public void setDeliveryConfig(PersistableStoreDeliveryConfig deliveryConfig) {
		this.deliveryConfig = deliveryConfig;
	}

	public List<PersistableStoreDeliveryZone> getDeliveryZones() {
		return deliveryZones;
	}

	public void setDeliveryZones(List<PersistableStoreDeliveryZone> deliveryZones) {
		this.deliveryZones = deliveryZones;
	}
}
