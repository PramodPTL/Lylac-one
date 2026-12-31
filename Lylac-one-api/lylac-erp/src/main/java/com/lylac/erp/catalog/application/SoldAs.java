package com.lylac.erp.catalog.application;

import java.math.BigDecimal;

/**
 * What the online shop sells a product as (units plan, phase 5, ADR 0051): one {@code unit} holding {@code factor}
 * {@code baseUnit}, each base unit containing {@code contentQuantity} {@code contentUnit} (10 ML), when set. Content
 * is a description only.
 */
public record SoldAs(String unit, int factor, String baseUnit, BigDecimal contentQuantity, String contentUnit) {
}
