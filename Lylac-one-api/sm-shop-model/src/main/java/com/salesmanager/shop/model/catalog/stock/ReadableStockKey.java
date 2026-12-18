package com.salesmanager.shop.model.catalog.stock;

import java.io.Serializable;
import java.util.Date;

/** A new stock key, returned once when it is made (ADR 0022). */
public class ReadableStockKey implements Serializable {

    private static final long serialVersionUID = 1L;

    private String key;
    private Date created;

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public Date getCreated() {
        return created == null ? null : new Date(created.getTime());
    }

    public void setCreated(Date created) {
        this.created = created == null ? null : new Date(created.getTime());
    }
}
