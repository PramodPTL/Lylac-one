package com.lylac.erp.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A pack of a medicine in the shared list: how many base units it holds, and whether it is sold whole. */
@Embeddable
public class GlobalProductPack {

	@Column(name = "unit_code", nullable = false, length = 20)
	private String unitCode;

	@Column(name = "factor", nullable = false)
	private int factor;

	@Column(name = "sellable", nullable = false)
	private boolean sellable;

	protected GlobalProductPack() {
	}

	public GlobalProductPack(String unitCode, int factor, boolean sellable) {
		this.unitCode = unitCode;
		this.factor = factor;
		this.sellable = sellable;
	}

	public String getUnitCode() { return unitCode; }
	public int getFactor() { return factor; }
	public boolean isSellable() { return sellable; }

	@Override
	public boolean equals(Object o) {
		return o instanceof GlobalProductPack p && factor == p.factor && sellable == p.sellable
				&& java.util.Objects.equals(unitCode, p.unitCode);
	}

	@Override
	public int hashCode() {
		return java.util.Objects.hash(unitCode, factor, sellable);
	}
}
