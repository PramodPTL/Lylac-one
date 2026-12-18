package com.salesmanager.core.model.storefront;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Pharmacy details of one product (ADR 0021), kept beside Shopizer's {@link Product} so its table
 * stays unchanged. A product with no row has no pharmacy details yet.
 */
@Entity
@Table(name = "PHARMACY_PRODUCT", schema = "lylac_storefront")
public class PharmacyProduct extends StorefrontEntity {

    private static final long serialVersionUID = 1L;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PRODUCT_ID", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MERCHANT_ID", nullable = false)
    private MerchantStore merchantStore;

    @Column(name = "PRESCRIPTION_REQUIRED", nullable = false)
    private boolean prescriptionRequired;

    /** A code from {@code PharmacySchedules}; null when the store has not set one. */
    @Column(name = "DRUG_SCHEDULE", length = 10)
    private String drugSchedule;

    @Column(name = "COMPOSITION", length = 2000)
    private String composition;

    @Column(name = "HSN_CODE", length = 8)
    private String hsnCode;

    /** GST rate in percent, for example 12.00. */
    @Column(name = "GST_RATE", precision = 5, scale = 2)
    private BigDecimal gstRate;

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public MerchantStore getMerchantStore() {
        return merchantStore;
    }

    public void setMerchantStore(MerchantStore merchantStore) {
        this.merchantStore = merchantStore;
    }

    public boolean isPrescriptionRequired() {
        return prescriptionRequired;
    }

    public void setPrescriptionRequired(boolean prescriptionRequired) {
        this.prescriptionRequired = prescriptionRequired;
    }

    public String getDrugSchedule() {
        return drugSchedule;
    }

    public void setDrugSchedule(String drugSchedule) {
        this.drugSchedule = drugSchedule;
    }

    public String getComposition() {
        return composition;
    }

    public void setComposition(String composition) {
        this.composition = composition;
    }

    public String getHsnCode() {
        return hsnCode;
    }

    public void setHsnCode(String hsnCode) {
        this.hsnCode = hsnCode;
    }

    public BigDecimal getGstRate() {
        return gstRate;
    }

    public void setGstRate(BigDecimal gstRate) {
        this.gstRate = gstRate;
    }
}
