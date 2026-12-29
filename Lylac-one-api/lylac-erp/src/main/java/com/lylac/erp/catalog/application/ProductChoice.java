package com.lylac.erp.catalog.application;

import java.util.List;

/** A product as a search box offers it: what tells two medicines of nearly the same name apart. */
public record ProductChoice(Long productId, String sku, String name, String baseUnit, String strength,
		String manufacturer, List<Pack> packs) {

	public record Pack(String unitCode, int factor) {
	}
}
