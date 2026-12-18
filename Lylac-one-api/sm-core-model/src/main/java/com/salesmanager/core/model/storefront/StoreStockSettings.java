package com.salesmanager.core.model.storefront;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * A store's stock import settings (ADR 0022): the quantity below which the storefront says "low
 * stock", and the hash of the key a pharmacy's own software uses to send stock counts. The key
 * itself is shown once when it is made and never stored.
 */
@Entity
@Table(name = "STORE_STOCK_SETTINGS", schema = "lylac_storefront")
public class StoreStockSettings extends StorefrontEntity {

    private static final long serialVersionUID = 1L;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MERCHANT_ID", nullable = false, unique = true)
    private MerchantStore merchantStore;

    @Column(name = "LOW_STOCK_THRESHOLD")
    private Integer lowStockThreshold;

    /** SHA-256 of the stock key, in lower-case hex. */
    @Column(name = "API_KEY_HASH", length = 64)
    private String apiKeyHash;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "API_KEY_CREATED")
    private Date apiKeyCreated;

    public MerchantStore getMerchantStore() {
        return merchantStore;
    }

    public void setMerchantStore(MerchantStore merchantStore) {
        this.merchantStore = merchantStore;
    }

    public Integer getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(Integer lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }

    public String getApiKeyHash() {
        return apiKeyHash;
    }

    public void setApiKeyHash(String apiKeyHash) {
        this.apiKeyHash = apiKeyHash;
    }

    public Date getApiKeyCreated() {
        return apiKeyCreated == null ? null : new Date(apiKeyCreated.getTime());
    }

    public void setApiKeyCreated(Date apiKeyCreated) {
        this.apiKeyCreated = apiKeyCreated == null ? null : new Date(apiKeyCreated.getTime());
    }
}
