package com.salesmanager.shop.model.catalog.stock;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * A stock import (ADR 0022): when the pharmacy counted, as an ISO-8601 time such as
 * 2026-12-18T09:30:00+05:30 (now when left out), and the quantity counted for each SKU.
 */
public class PersistableStockImport implements Serializable {

    private static final long serialVersionUID = 1L;

    private String countedAt;
    private List<Item> items = new ArrayList<>();

    public String getCountedAt() {
        return countedAt;
    }

    public void setCountedAt(String countedAt) {
        this.countedAt = countedAt;
    }

    public List<Item> getItems() {
        return items;
    }

    public void setItems(List<Item> items) {
        this.items = items;
    }

    public static class Item implements Serializable {

        private static final long serialVersionUID = 1L;

        private String sku;
        private Integer quantity;

        public Item() {
        }

        public Item(String sku, Integer quantity) {
            this.sku = sku;
            this.quantity = quantity;
        }

        public String getSku() {
            return sku;
        }

        public void setSku(String sku) {
            this.sku = sku;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }
    }
}
