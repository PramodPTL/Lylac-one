package com.salesmanager.core.business.services.catalog.product.stock;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.constants.SchemaConstant;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * The one stock row of a product in a store: the row checkout reduces (plan module 6.3), a stock
 * import sets (ADR 0022) and the product read API shows.
 */
public final class ProductStock {

    private ProductStock() {
    }

    /**
     * The store's own row for all regions, else the store's first row, else null. With no store,
     * every row counts.
     */
    public static ProductAvailability row(Product product, MerchantStore store) {
        if (product == null || product.getAvailabilities() == null) {
            return null;
        }
        List<ProductAvailability> rows = product.getAvailabilities().stream()
                .filter(a -> a.getMerchantStore() == null || store == null
                        || Objects.equals(a.getMerchantStore().getId(), store.getId()))
                .collect(Collectors.toList());
        return rows.stream()
                .filter(a -> StringUtils.isBlank(a.getRegion()) || SchemaConstant.ALL_REGIONS.equals(a.getRegion()))
                .filter(a -> StringUtils.isBlank(a.getRegionVariant()))
                .findFirst()
                .orElse(rows.isEmpty() ? null : rows.get(0));
    }

    /** The row's quantity, 0 when it has none. */
    public static int quantity(ProductAvailability row) {
        return row == null || row.getProductQuantity() == null ? 0 : row.getProductQuantity();
    }
}
