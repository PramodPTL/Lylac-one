package com.salesmanager.core.model.storefront;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.UniqueConstraint;

import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * The last stock count imported for one SKU of a store (ADR 0022). An import counted before this
 * one is ignored for that SKU.
 */
@Entity
@Table(name = "STORE_STOCK_COUNT", schema = "lylac_storefront",
        uniqueConstraints = @UniqueConstraint(columnNames = { "MERCHANT_ID", "SKU" }))
public class StoreStockCount extends StorefrontEntity {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MERCHANT_ID", nullable = false)
    private MerchantStore merchantStore;

    @Column(name = "SKU", nullable = false, length = 255)
    private String sku;

    /** The quantity the pharmacy counted, before orders placed after the count were taken off. */
    @Column(name = "QUANTITY", nullable = false)
    private int quantity;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "COUNTED_AT", nullable = false)
    private Date countedAt;

    public MerchantStore getMerchantStore() {
        return merchantStore;
    }

    public void setMerchantStore(MerchantStore merchantStore) {
        this.merchantStore = merchantStore;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Date getCountedAt() {
        return countedAt == null ? null : new Date(countedAt.getTime());
    }

    public void setCountedAt(Date countedAt) {
        this.countedAt = countedAt == null ? null : new Date(countedAt.getTime());
    }
}
