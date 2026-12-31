package com.lylac.erp.catalog.application;

import java.util.Comparator;
import java.util.List;

import com.lylac.erp.catalog.domain.ProductUnit;

/**
 * What one online unit of a product is (ADR 0051): its sellable STRIP, else its smallest sellable pack, else its
 * base unit. The shop price and shop quantity are for one of it. StoreProductQuery works out the same factor in SQL.
 */
public record OnlineUnit(String code, int factor) {

	public static OnlineUnit of(String baseUnit, List<ProductUnit> units) {
		List<ProductUnit> packs = units.stream().filter(u -> u.isSellable() && u.getFactor() > 1).toList();
		return packs.stream().filter(u -> "STRIP".equals(u.getUnitCode())).findFirst()
				.or(() -> packs.stream().min(Comparator.comparingInt(ProductUnit::getFactor)))
				.map(u -> new OnlineUnit(u.getUnitCode(), u.getFactor()))
				.orElse(new OnlineUnit(baseUnit, 1));
	}

	/** "STRIP of 12" or "TABLET", as a message names it. */
	public String label() {
		return factor == 1 ? code : code + " of " + factor;
	}
}
