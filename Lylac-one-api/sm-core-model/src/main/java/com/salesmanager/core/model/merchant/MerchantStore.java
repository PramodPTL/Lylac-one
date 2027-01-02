package com.salesmanager.core.model.merchant;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.salesmanager.core.constants.MeasureUnit;
import com.salesmanager.core.model.common.audit.AuditSection;
import com.salesmanager.core.model.common.audit.Auditable;
import com.salesmanager.core.model.generic.SalesManagerEntity;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.reference.zone.Zone;
import com.salesmanager.core.model.storefront.*;
import com.salesmanager.core.utils.CloneUtils;
import lombok.Data;
import lombok.Getter;
import com.salesmanager.core.constants.SchemaConstant;

@Entity
@Table(name = "MERCHANT_STORE",
	indexes = @Index(columnList = "LINEAGE"),
	// One store per web address name (ADR 0006). PostgreSQL migration V4 adds the same constraint.
	uniqueConstraints = @UniqueConstraint(name = "UK_MERCHANT_STORE_SLUG", columnNames = "STORE_SLUG"))
public class MerchantStore extends SalesManagerEntity<Integer, MerchantStore> implements Auditable {

  private static final long serialVersionUID = 1L;

  public final static String DEFAULT_STORE = "DEFAULT";
  
  public MerchantStore(Integer id, String code, String name) {
	  this.id = id;
	  this.code = code;
	  this.storename = name;
	  
  }

  public MerchantStore(Integer id, String code, String name, String storeEmailAddress) {
    this.id = id;
    this.code = code;
    this.storename = name;
    this.storeEmailAddress = storeEmailAddress;
  }



	@Id
	@Column(name = "MERCHANT_ID", unique = true, nullable = false)
	@SequenceGenerator(name = "merchant_store_seq", sequenceName = "merchant_store_seq", allocationSize = SchemaConstant.ID_ALLOCATION_SIZE)
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "merchant_store_seq")
	private Integer id;

	@Embedded
	private AuditSection auditSection = new AuditSection();

	@JsonIgnore
	@ManyToOne
	@JoinColumn(name = "PARENT_ID")
	private MerchantStore parent;

	@JsonIgnore
	@OneToMany(mappedBy = "parent", cascade = CascadeType.REMOVE)
	private Set<MerchantStore> stores = new HashSet<MerchantStore>();

	@Column(name = "IS_RETAILER")
	private Boolean retailer = false;

	@NotEmpty
	@Column(name = "STORE_NAME", nullable = false, length = 100)
	private String storename;

	@NotEmpty
	@Pattern(regexp = "^[a-zA-Z0-9_]*$")
	@Column(name = "STORE_CODE", nullable = false, unique = true, length = 100)
	private String code;
	
    @Column(name = "LINEAGE")
    private String lineage;

    @Column(name = "STORE_SLUG", length = 150)
    private String storeSlug;

    @Column(name = "STORE_DESCRIPTION", columnDefinition = "text")
    private String storeDescription;

    @Column(name = "STORE_SHORT_DESCRIPTION", length = 500)
    private String storeShortDescription;

    @Column(name = "COVER_IMAGE_URL", length = 500)
    private String coverImageUrl;

    @Column(name = "FAVICON_URL", length = 500)
    private String faviconUrl;

    @Column(name = "STATUS", length = 30)
    private String status;

    @Column(name = "IS_VERIFIED")
    private Boolean verified = false;

    @Column(name = "IS_FEATURED")
    private Boolean featured = false;

    @Column(name = "ACCEPTING_ORDERS")
    private Boolean acceptingOrders = true;

    @Column(name = "LATITUDE", precision = 10, scale = 7)
    private java.math.BigDecimal latitude;

    @Column(name = "LONGITUDE", precision = 10, scale = 7)
    private java.math.BigDecimal longitude;

    @Column(name = "GOOGLE_PLACE_ID", length = 255)
    private String googlePlaceId;

    @Column(name = "SUPPORT_EMAIL", length = 100)
    private String supportEmail;

    @Column(name = "WHATSAPP_NUMBER", length = 30)
    private String whatsappNumber;

    @Column(name = "PHARMACY_LICENSE_NUMBER", length = 100)
    private String pharmacyLicenseNumber;

    @Column(name = "GST_NUMBER", length = 30)
    private String gstNumber;

    @Column(name = "DRUG_LICENSE_NUMBER", length = 100)
    private String drugLicenseNumber;

    @Column(name = "FSSAI_NUMBER", length = 14)
    private String fssaiNumber;

    @Temporal(TemporalType.DATE)
    @Column(name = "LICENSE_EXPIRY_DATE")
    private Date licenseExpiryDate;

    @Column(name = "VERSION")
    private Long version = 0L;

    @Column(name = "CREATED_BY")
    private Long createdBy;

    @Column(name = "MODIFIED_BY")
    private Long modifiedBy;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "DELETED_AT")
    private Date deletedAt;

    @NotEmpty
    @Column(name = "STORE_PHONE", length = 50)
    private String storephone;

	@Column(name = "STORE_ADDRESS")
	private String storeaddress;

	@NotEmpty
	@Column(name = "STORE_CITY", length = 100)
	private String storecity;

	@NotEmpty
	@Column(name = "STORE_POSTAL_CODE", length = 15)
	private String storepostalcode;

	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY, targetEntity = Country.class)
	@JoinColumn(name = "COUNTRY_ID", nullable = false, updatable = true)
	private Country country;

	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY, targetEntity = Zone.class)
	@JoinColumn(name = "ZONE_ID", nullable = true, updatable = true)
	private Zone zone;

	@Column(name = "STORE_STATE_PROV", length = 100)
	private String storestateprovince;

	@Column(name = "WEIGHTUNITCODE", length = 5)
	private String weightunitcode = MeasureUnit.LB.name();

	@Column(name = "SEIZEUNITCODE", length = 5)
	private String seizeunitcode = MeasureUnit.IN.name();

	@Temporal(TemporalType.DATE)
	@Column(name = "IN_BUSINESS_SINCE")
	private Date inBusinessSince = new Date();

	@Transient
	private String dateBusinessSince;

	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY, targetEntity = Language.class)
	@JoinColumn(name = "LANGUAGE_ID", nullable = false)
	private Language defaultLanguage;

	@JsonIgnore
	@NotEmpty
	@ManyToMany(fetch = FetchType.LAZY)
	@JoinTable(name = "MERCHANT_LANGUAGE")
	private List<Language> languages = new ArrayList<Language>();

	@Column(name = "USE_CACHE")
	private boolean useCache = false;

	@Column(name = "STORE_TEMPLATE", length = 25)
	private String storeTemplate;

	@Column(name = "INVOICE_TEMPLATE", length = 25)
	private String invoiceTemplate;

	@Column(name = "DOMAIN_NAME", length = 80)
	private String domainName;

	@JsonIgnore
	@Column(name = "CONTINUESHOPPINGURL", length = 150)
	private String continueshoppingurl;

	@Email
	@NotEmpty
	@Column(name = "STORE_EMAIL", length = 60, nullable = false)
	private String storeEmailAddress;

	@JsonIgnore
	@Column(name = "STORE_LOGO", length = 100)
	private String storeLogo;

	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY, targetEntity = Currency.class)
	@JoinColumn(name = "CURRENCY_ID", nullable = false)
	private Currency currency;

	@Column(name = "CURRENCY_FORMAT_NATIONAL")
	private boolean currencyFormatNational;

	public MerchantStore() {
	}

	public boolean isUseCache() {
		return useCache;
	}

	public void setUseCache(boolean useCache) {
		this.useCache = useCache;
	}

	@Override
	public void setId(Integer id) {
		this.id = id;
	}

	@Override
	public Integer getId() {
		return this.id;
	}

	public String getStorename() {
		return storename;
	}

	public void setStorename(String storename) {
		this.storename = storename;
	}

	public String getStorephone() {
		return storephone;
	}

	public void setStorephone(String storephone) {
		this.storephone = storephone;
	}

	public String getStoreaddress() {
		return storeaddress;
	}

	public void setStoreaddress(String storeaddress) {
		this.storeaddress = storeaddress;
	}

	public String getStorecity() {
		return storecity;
	}

	public void setStorecity(String storecity) {
		this.storecity = storecity;
	}

	public String getStorepostalcode() {
		return storepostalcode;
	}

	public void setStorepostalcode(String storepostalcode) {
		this.storepostalcode = storepostalcode;
	}

	public Country getCountry() {
		return country;
	}

	public void setCountry(Country country) {
		this.country = country;
	}

	public Zone getZone() {
		return zone;
	}

	public void setZone(Zone zone) {
		this.zone = zone;
	}

	public String getStorestateprovince() {
		return storestateprovince;
	}

	public void setStorestateprovince(String storestateprovince) {
		this.storestateprovince = storestateprovince;
	}

	public Currency getCurrency() {
		return currency;
	}

	public void setCurrency(Currency currency) {
		this.currency = currency;
	}

	public String getWeightunitcode() {
		return weightunitcode;
	}

	public void setWeightunitcode(String weightunitcode) {
		this.weightunitcode = weightunitcode;
	}

	public String getSeizeunitcode() {
		return seizeunitcode;
	}

	public void setSeizeunitcode(String seizeunitcode) {
		this.seizeunitcode = seizeunitcode;
	}

	public Date getInBusinessSince() {
		return CloneUtils.clone(inBusinessSince);
	}

	public void setInBusinessSince(Date inBusinessSince) {
		this.inBusinessSince = CloneUtils.clone(inBusinessSince);
	}

	public Language getDefaultLanguage() {
		return defaultLanguage;
	}

	public void setDefaultLanguage(Language defaultLanguage) {
		this.defaultLanguage = defaultLanguage;
	}

	public List<Language> getLanguages() {
		return languages;
	}

	public void setLanguages(List<Language> languages) {
		this.languages = languages;
	}

	public String getStoreLogo() {
		return storeLogo;
	}

	public void setStoreLogo(String storeLogo) {
		this.storeLogo = storeLogo;
	}

	public String getStoreTemplate() {
		return storeTemplate;
	}

	public void setStoreTemplate(String storeTemplate) {
		this.storeTemplate = storeTemplate;
	}

	public String getInvoiceTemplate() {
		return invoiceTemplate;
	}

	public void setInvoiceTemplate(String invoiceTemplate) {
		this.invoiceTemplate = invoiceTemplate;
	}

	public String getDomainName() {
		return domainName;
	}

	public void setDomainName(String domainName) {
		this.domainName = domainName;
	}

	public String getContinueshoppingurl() {
		return continueshoppingurl;
	}

	public void setContinueshoppingurl(String continueshoppingurl) {
		this.continueshoppingurl = continueshoppingurl;
	}

	public String getStoreEmailAddress() {
		return storeEmailAddress;
	}

	public void setStoreEmailAddress(String storeEmailAddress) {
		this.storeEmailAddress = storeEmailAddress;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getLineage() {
		return lineage;
	}

	public void setLineage(String lineage) {
		this.lineage = lineage;
	}

	public String getStoreSlug() {
		return storeSlug;
	}

	public void setStoreSlug(String storeSlug) {
		this.storeSlug = storeSlug;
	}

	public String getStoreDescription() {
		return storeDescription;
	}

	public void setStoreDescription(String storeDescription) {
		this.storeDescription = storeDescription;
	}

	public String getStoreShortDescription() {
		return storeShortDescription;
	}

	public void setStoreShortDescription(String storeShortDescription) {
		this.storeShortDescription = storeShortDescription;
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

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public Boolean getVerified() {
		return verified;
	}

	public void setVerified(Boolean verified) {
		this.verified = verified;
	}

	public Boolean getFeatured() {
		return featured;
	}

	public void setFeatured(Boolean featured) {
		this.featured = featured;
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

	public Date getLicenseExpiryDate() {
		return CloneUtils.clone(licenseExpiryDate);
	}

	public void setLicenseExpiryDate(Date licenseExpiryDate) {
		this.licenseExpiryDate = CloneUtils.clone(licenseExpiryDate);
	}

	public Long getVersion() {
		return version;
	}

	public void setVersion(Long version) {
		this.version = version;
	}

	public Long getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(Long createdBy) {
		this.createdBy = createdBy;
	}

	public Long getModifiedBy() {
		return modifiedBy;
	}

	public void setModifiedBy(Long modifiedBy) {
		this.modifiedBy = modifiedBy;
	}

	public Date getDeletedAt() {
		return CloneUtils.clone(deletedAt);
	}

	public void setDeletedAt(Date deletedAt) {
		this.deletedAt = CloneUtils.clone(deletedAt);
	}

	public void setDateBusinessSince(String dateBusinessSince) {
		this.dateBusinessSince = dateBusinessSince;
	}

	public String getDateBusinessSince() {
		return dateBusinessSince;
	}

	public void setCurrencyFormatNational(boolean currencyFormatNational) {
		this.currencyFormatNational = currencyFormatNational;
	}

	public boolean isCurrencyFormatNational() {
		return currencyFormatNational;
	}

	@Override
	public AuditSection getAuditSection() {
		return this.auditSection;
	}

	@Override
	public void setAuditSection(AuditSection audit) {
		this.auditSection = audit;

	}

	public MerchantStore getParent() {
		return parent;
	}

	public void setParent(MerchantStore parent) {
		this.parent = parent;
	}

	public Set<MerchantStore> getStores() {
		return stores;
	}

	public void setStores(Set<MerchantStore> stores) {
		this.stores = stores;
	}

	public Boolean isRetailer() {
		return retailer;
	}


	public void setRetailer(Boolean retailer) {
		this.retailer = retailer;
	}


    @OneToOne(
			mappedBy = "merchantStore",
			fetch = FetchType.LAZY,
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private StoreDeliveryConfig deliveryConfig;

	public void setDeliveryConfig(StoreDeliveryConfig deliveryConfig) {
		this.deliveryConfig = deliveryConfig;

		if (deliveryConfig != null) {
			deliveryConfig.setMerchantStore(this);
		}
	}
	public StoreDeliveryConfig getDeliveryConfig() {
		return deliveryConfig;
	}

	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StoreBusinessHours> businessHours = new HashSet<>();

	public Set<StoreBusinessHours> getBusinessHours() {
		return businessHours;
	}

	public void setBusinessHours(Set<StoreBusinessHours> businessHours) {
		this.businessHours = businessHours;
	}

	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StoreDeliveryZone> deliveryZones = new HashSet<>();

	public Set<StoreDeliveryZone> getDeliveryZones() {
		return deliveryZones;
	}

	public void setDeliveryZones(Set<StoreDeliveryZone> deliveryZones) {
		this.deliveryZones = deliveryZones;
	}


	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StoreHomepageSection> homepageSections = new HashSet<>();
	public Set<StoreHomepageSection> getHomepageSections() {
		return homepageSections;
	}

	public void setHomepageSections(Set<StoreHomepageSection> homepageSections) {
		this.homepageSections = homepageSections;
	}
	public void addHomepageSection(StoreHomepageSection section) {
		homepageSections.add(section);
		section.setMerchantStore(this);
	}

	public void removeHomepageSection(StoreHomepageSection section) {
		homepageSections.remove(section);
		section.setMerchantStore(null);
	}

	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StoreNavigation> navigations = new HashSet<>();
	public Set<StoreNavigation> getNavigations() {
		return navigations;
	}

	public void setNavigations(Set<StoreNavigation> navigations) {
		this.navigations = navigations;
	}
	public void addNavigation(StoreNavigation navigation) {
		navigations.add(navigation);
		navigation.setMerchantStore(this);
	}

	public void removeNavigation(StoreNavigation navigation) {
		navigations.remove(navigation);
		navigation.setMerchantStore(null);
	}

	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StorePage> pages = new HashSet<>();
	public Set<StorePage> getPages() {
		return pages;
	}

	public void setPages(Set<StorePage> pages) {
		this.pages = pages;
	}
	public void addPage(StorePage page) {
		pages.add(page);
		page.setMerchantStore(this);
	}

	public void removePage(StorePage page) {
		pages.remove(page);
		page.setMerchantStore(null);
	}
	@OneToOne(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true,
			fetch = FetchType.LAZY
	)
	private StorePaymentConfig paymentConfig;
	public StorePaymentConfig getPaymentConfig() {
		return paymentConfig;
	}

	public void setPaymentConfig(StorePaymentConfig paymentConfig) {
		this.paymentConfig = paymentConfig;

		if (paymentConfig != null) {
			paymentConfig.setMerchantStore(this);
		}
	}
	public void removePaymentConfig() {
		if (this.paymentConfig != null) {
			this.paymentConfig.setMerchantStore(null);
			this.paymentConfig = null;
		}
	}
	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StorePolicy> policies = new HashSet<>();
	public Set<StorePolicy> getPolicies() {
		return policies;
	}

	public void setPolicies(Set<StorePolicy> policies) {
		this.policies = policies;
	}
	public void addPolicy(StorePolicy policy) {
		policies.add(policy);
		policy.setMerchantStore(this);
	}

	public void removePolicy(StorePolicy policy) {
		policies.remove(policy);
		policy.setMerchantStore(null);
	}
	@OneToOne(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true,
			fetch = FetchType.LAZY
	)
	private StoreSeoConfig seoConfig;
	public StoreSeoConfig getSeoConfig() {
		return seoConfig;
	}
	public void setSeoConfig(StoreSeoConfig seoConfig) {
		this.seoConfig = seoConfig;

		if (seoConfig != null) {
			seoConfig.setMerchantStore(this);
		}
	}
	public void removeSeoConfig() {
		if (this.seoConfig != null) {
			this.seoConfig.setMerchantStore(null);
			this.seoConfig = null;
		}
	}
	@OneToMany(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true
	)
	private Set<StoreSocialLink> socialLinks = new HashSet<>();
	public Set<StoreSocialLink> getSocialLinks() {
		return socialLinks;
	}

	public void setSocialLinks(Set<StoreSocialLink> socialLinks) {
		this.socialLinks = socialLinks;
	}
	public void addSocialLink(StoreSocialLink socialLink) {
		socialLinks.add(socialLink);
		socialLink.setMerchantStore(this);
	}

	public void removeSocialLink(StoreSocialLink socialLink) {
		socialLinks.remove(socialLink);
		socialLink.setMerchantStore(null);
	}
	@OneToOne(
			mappedBy = "merchantStore",
			cascade = CascadeType.ALL,
			orphanRemoval = true,
			fetch = FetchType.LAZY
	)
	private StoreThemeConfig themeConfig;
	public StoreThemeConfig getThemeConfig() {
		return themeConfig;
	}
	public void setThemeConfig(StoreThemeConfig themeConfig) {
		this.themeConfig = themeConfig;

		if (themeConfig != null) {
			themeConfig.setMerchantStore(this);
		}
	}
	public void removeThemeConfig() {
		if (this.themeConfig != null) {
			this.themeConfig.setMerchantStore(null);
			this.themeConfig = null;
		}
	}
}
