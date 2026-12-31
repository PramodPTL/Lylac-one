package com.salesmanager.shop.store.controller.pharmacy;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.SoldAs;
import com.salesmanager.shop.model.catalog.product.ReadableMinimalProduct;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.ReadableSoldAs;
import com.salesmanager.shop.model.order.ReadableOrderProduct;

/**
 * Sets {@code soldAs} on products, cart items and order lines the shop shows (units plan, phase 5), one query for each
 * list, so a price or quantity reads as "1 strip · 12 tablets". A product without ERP unit setup keeps none, and the
 * shop shows what it showed before.
 */
@Component
public class SoldAsAttacher {

	private final ObjectProvider<CatalogService> catalog;

	public SoldAsAttacher(ObjectProvider<CatalogService> catalog) {
		this.catalog = catalog;
	}

	public void products(Collection<? extends ReadableProduct> products) {
		CatalogService c = catalog.getIfAvailable();
		if (c == null || products == null || products.isEmpty()) {
			return;
		}
		Map<Long, SoldAs> found = c.soldAs(products.stream().filter(Objects::nonNull).map(ReadableProduct::getId)
				.filter(Objects::nonNull).distinct().toList());
		products.stream().filter(Objects::nonNull).forEach(p -> p.setSoldAs(readable(found.get(p.getId()))));
	}

	/** Cart items, by SKU within the cart's store. */
	public void cartItems(Integer storeId, Collection<? extends ReadableMinimalProduct> items) {
		CatalogService c = catalog.getIfAvailable();
		if (c == null || storeId == null || items == null || items.isEmpty()) {
			return;
		}
		List<String> skus = items.stream().filter(Objects::nonNull).map(ReadableMinimalProduct::getSku)
				.filter(Objects::nonNull).distinct().toList();
		Map<String, SoldAs> found = c.soldAsBySku(storeId, skus);
		items.stream().filter(Objects::nonNull).forEach(i -> i.setSoldAs(readable(found.get(i.getSku()))));
	}

	/** An order's lines, by SKU within the order's store; the unit is the product's online unit today. */
	public void orderLines(Integer storeId, Collection<ReadableOrderProduct> lines) {
		CatalogService c = catalog.getIfAvailable();
		if (c == null || storeId == null || lines == null || lines.isEmpty()) {
			return;
		}
		Map<String, SoldAs> found = c.soldAsBySku(storeId, lines.stream().filter(Objects::nonNull)
				.map(ReadableOrderProduct::getSku).filter(Objects::nonNull).distinct().toList());
		lines.stream().filter(Objects::nonNull).forEach(l -> l.setSoldAs(readable(found.get(l.getSku()))));
	}

	/** The same for one SKU, for texts such as the order e-mail. */
	public Map<String, SoldAs> bySku(Integer storeId, Collection<String> skus) {
		CatalogService c = catalog.getIfAvailable();
		return c == null || storeId == null || skus == null || skus.isEmpty() ? Map.of() : c.soldAsBySku(storeId, skus);
	}

	/**
	 * An ordered quantity with what it is, for texts outside the shop such as the order e-mail: "2 STRIP (24 TABLET)",
	 * "1 BOTTLE (100 ML)", or the number alone without unit setup.
	 */
	public static String quantityText(int quantity, SoldAs s) {
		if (s == null || s.unit() == null) {
			return String.valueOf(quantity);
		}
		if (s.factor() > 1) {
			return quantity + " " + s.unit() + " (" + ((long) quantity * s.factor()) + " " + s.baseUnit() + ")";
		}
		if (s.contentQuantity() != null && s.contentUnit() != null) {
			return quantity + " " + s.unit() + " (" + s.contentQuantity().stripTrailingZeros().toPlainString() + " "
					+ s.contentUnit() + (quantity > 1 ? " each" : "") + ")";
		}
		return quantity + " " + s.unit();
	}

	private static ReadableSoldAs readable(SoldAs s) {
		return s == null ? null
				: new ReadableSoldAs(s.unit(), s.factor(), s.baseUnit(), s.contentQuantity(), s.contentUnit());
	}
}
