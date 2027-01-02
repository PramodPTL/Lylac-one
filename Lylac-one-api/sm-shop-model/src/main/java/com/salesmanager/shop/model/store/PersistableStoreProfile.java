package com.salesmanager.shop.model.store;

import java.io.Serializable;

/**
 * Profile fields a store admin may edit. Null fields are left as they are.
 * verified, featured, status and the slug are not here on purpose: the platform sets them.
 * licenseExpiryDate is yyyy-MM-dd.
 */
public class PersistableStoreProfile implements Serializable {

	private static final long serialVersionUID = 1L;

	private String description;
	private String shortDescription;
	private String coverImageUrl;
	private String faviconUrl;
	private Boolean acceptingOrders;
	private java.math.BigDecimal latitude;
	private java.math.BigDecimal longitude;
	private String googlePlaceId;
	private String supportEmail;
	private String whatsappNumber;
	private String pharmacyLicenseNumber;
	private String gstNumber;
	private String drugLicenseNumber;
	/** The FSSAI food licence, 14 digits: for a pharmacy that sells supplements and food. */
	private String fssaiNumber;
	private String licenseExpiryDate;

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getShortDescription() {
		return shortDescription;
	}

	public void setShortDescription(String shortDescription) {
		this.shortDescription = shortDescription;
	}

	public String getCoverImageUrl() {
		return coverImageUrl;
	}

	public void setCoverImageUrl(String coverImageUrl) {
		this.coverImageUrl = coverImageUrl;
	}

	public String getFaviconUrl() {
		return faviconUrl;
	}

	public void setFaviconUrl(String faviconUrl) {
		this.faviconUrl = faviconUrl;
	}

	public Boolean getAcceptingOrders() {
		return acceptingOrders;
	}

	public void setAcceptingOrders(Boolean acceptingOrders) {
		this.acceptingOrders = acceptingOrders;
	}

	public java.math.BigDecimal getLatitude() {
		return latitude;
	}

	public void setLatitude(java.math.BigDecimal latitude) {
		this.latitude = latitude;
	}

	public java.math.BigDecimal getLongitude() {
		return longitude;
	}

	public void setLongitude(java.math.BigDecimal longitude) {
		this.longitude = longitude;
	}

	public String getGooglePlaceId() {
		return googlePlaceId;
	}

	public void setGooglePlaceId(String googlePlaceId) {
		this.googlePlaceId = googlePlaceId;
	}

	public String getSupportEmail() {
		return supportEmail;
	}

	public void setSupportEmail(String supportEmail) {
		this.supportEmail = supportEmail;
	}

	public String getWhatsappNumber() {
		return whatsappNumber;
	}

	public void setWhatsappNumber(String whatsappNumber) {
		this.whatsappNumber = whatsappNumber;
	}

	public String getPharmacyLicenseNumber() {
		return pharmacyLicenseNumber;
	}

	public void setPharmacyLicenseNumber(String pharmacyLicenseNumber) {
		this.pharmacyLicenseNumber = pharmacyLicenseNumber;
	}

	public String getGstNumber() {
		return gstNumber;
	}

	public void setGstNumber(String gstNumber) {
		this.gstNumber = gstNumber;
	}

	public String getFssaiNumber() {
		return fssaiNumber;
	}

	public void setFssaiNumber(String fssaiNumber) {
		this.fssaiNumber = fssaiNumber;
	}

	public String getDrugLicenseNumber() {
		return drugLicenseNumber;
	}

	public void setDrugLicenseNumber(String drugLicenseNumber) {
		this.drugLicenseNumber = drugLicenseNumber;
	}

	public String getLicenseExpiryDate() {
		return licenseExpiryDate;
	}

	public void setLicenseExpiryDate(String licenseExpiryDate) {
		this.licenseExpiryDate = licenseExpiryDate;
	}

}
