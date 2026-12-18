package com.salesmanager.shop.model.catalog.stock;

import java.io.Serializable;

/** The low-stock quantity to set; null turns the "low stock" label off (ADR 0022). */
public class PersistableStockSettings implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer lowStockThreshold;

    public Integer getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(Integer lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }
}
