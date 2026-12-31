package com.salesmanager.shop.model.catalog.product;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * What the shop sells a product as (units plan, phase 5): one {@code unit} (STRIP) holding {@code factor}
 * {@code baseUnit} (12 TABLET), and the content of one base unit (10 ML), when set. The price and the quantity a
 * shopper picks are for one {@code unit}. Absent for a product without unit setup.
 */
public class ReadableSoldAs implements Serializable {

	private static final long serialVersionUID = 1L;

	private String unit;
	private int factor;
	private String baseUnit;
	private BigDecimal contentQuantity;
	private String contentUnit;

	public ReadableSoldAs() {
	}

	public ReadableSoldAs(String unit, int factor, String baseUnit, BigDecimal contentQuantity, String contentUnit) {
		this.unit = unit;
		this.factor = factor;
		this.baseUnit = baseUnit;
		this.contentQuantity = contentQuantity;
		this.contentUnit = contentUnit;
	}

	public String getUnit() { return unit; }
	public void setUnit(String unit) { this.unit = unit; }
	public int getFactor() { return factor; }
	public void setFactor(int factor) { this.factor = factor; }
	public String getBaseUnit() { return baseUnit; }
	public void setBaseUnit(String baseUnit) { this.baseUnit = baseUnit; }
	public BigDecimal getContentQuantity() { return contentQuantity; }
	public void setContentQuantity(BigDecimal contentQuantity) { this.contentQuantity = contentQuantity; }
	public String getContentUnit() { return contentUnit; }
	public void setContentUnit(String contentUnit) { this.contentUnit = contentUnit; }
}
