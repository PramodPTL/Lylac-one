package com.lylac.erp.catalog.application;

/**
 * A product found for the counter. {@code barcodeUnit} is the sellable pack whose barcode is exactly the
 * text; {@code skuMatch} says the SKU is.
 */
public record SaleMatch(ProductInfo product, String genericName, String brand, boolean skuMatch, String barcodeUnit) {
}
