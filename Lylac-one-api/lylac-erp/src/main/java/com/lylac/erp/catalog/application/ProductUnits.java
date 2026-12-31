package com.lylac.erp.catalog.application;

import java.util.List;

/**
 * A product's base unit and its packs (factor above 1, smallest first), as a screen needs them to show a quantity
 * of base units as packs and loose units, such as 8 STRIP + 7 TABLET (103). Units plan, phase 3.
 */
public record ProductUnits(String baseUnit, List<Pack> packs) {

	/** One pack: {@code factor} base units in one {@code unitCode}. */
	public record Pack(String unitCode, int factor) {
	}

	/** For a product the business cannot see, or one with no profile: counted in UNIT, no packs. */
	public static final ProductUnits NONE = new ProductUnits("UNIT", List.of());
}
