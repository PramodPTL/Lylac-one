package com.salesmanager.shop.model.storefront.offer;

import java.util.ArrayList;
import java.util.List;

import com.salesmanager.shop.model.entity.ReadableList;

/** A page of the store's offers for its staff. */
public class ReadableOfferList extends ReadableList {

	private static final long serialVersionUID = 1L;

	private List<ReadableOffer> offers = new ArrayList<>();

	public List<ReadableOffer> getOffers() { return offers; }
	public void setOffers(List<ReadableOffer> offers) { this.offers = offers; }
}
