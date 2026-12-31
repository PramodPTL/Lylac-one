package com.salesmanager.shop.model.storefront.settings;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.salesmanager.shop.model.storefront.homepage.PersistableStoreHomepageSection;
import com.salesmanager.shop.model.storefront.hours.PersistableStoreBusinessHours;
import com.salesmanager.shop.model.storefront.policy.PersistableStorePolicy;
import com.salesmanager.shop.model.storefront.social.PersistableStoreSocialLink;
import com.salesmanager.shop.model.storefront.theme.PersistableStoreThemeConfig;

/** A store's look, opening hours, home page sections, policies and social links, as the admin reads and saves them. */
public class StorefrontSettings implements Serializable {

	private static final long serialVersionUID = 1L;

	private PersistableStoreThemeConfig themeConfig;
	private List<PersistableStoreBusinessHours> businessHours = new ArrayList<>();
	private List<PersistableStoreHomepageSection> homepageSections = new ArrayList<>();
	/** Not sent (null) on a save: the stored ones stay. */
	private List<PersistableStorePolicy> policies;
	/** Not sent (null) on a save: the stored ones stay. */
	private List<PersistableStoreSocialLink> socialLinks;

	public PersistableStoreThemeConfig getThemeConfig() {
		return themeConfig;
	}

	public void setThemeConfig(PersistableStoreThemeConfig themeConfig) {
		this.themeConfig = themeConfig;
	}

	public List<PersistableStoreBusinessHours> getBusinessHours() {
		return businessHours;
	}

	public void setBusinessHours(List<PersistableStoreBusinessHours> businessHours) {
		this.businessHours = businessHours;
	}

	public List<PersistableStoreHomepageSection> getHomepageSections() {
		return homepageSections;
	}

	public void setHomepageSections(List<PersistableStoreHomepageSection> homepageSections) {
		this.homepageSections = homepageSections;
	}

	public List<PersistableStorePolicy> getPolicies() {
		return policies;
	}

	public void setPolicies(List<PersistableStorePolicy> policies) {
		this.policies = policies;
	}

	public List<PersistableStoreSocialLink> getSocialLinks() {
		return socialLinks;
	}

	public void setSocialLinks(List<PersistableStoreSocialLink> socialLinks) {
		this.socialLinks = socialLinks;
	}
}
