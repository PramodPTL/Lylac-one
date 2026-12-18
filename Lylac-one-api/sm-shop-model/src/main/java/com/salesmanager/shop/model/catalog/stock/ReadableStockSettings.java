package com.salesmanager.shop.model.catalog.stock;

import java.io.Serializable;
import java.util.Date;

/** A store's stock import settings (ADR 0022). The key itself is never returned here. */
public class ReadableStockSettings implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer lowStockThreshold;
    private boolean keySet;
    private Date keyCreated;

    public Integer getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(Integer lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }

    public boolean isKeySet() {
        return keySet;
    }

    public void setKeySet(boolean keySet) {
        this.keySet = keySet;
    }

    public Date getKeyCreated() {
        return keyCreated == null ? null : new Date(keyCreated.getTime());
    }

    public void setKeyCreated(Date keyCreated) {
        this.keyCreated = keyCreated == null ? null : new Date(keyCreated.getTime());
    }
}
