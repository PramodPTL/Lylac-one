package com.salesmanager.shop.store.controller.store.facade;

import com.salesmanager.shop.store.facade.storefront.StorefrontSectionValidator;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.StoreBusinessHours;
import com.salesmanager.core.model.storefront.StoreHomepageSection;
import com.salesmanager.core.model.storefront.StoreThemeConfig;
import com.salesmanager.shop.model.storefront.homepage.PersistableStoreHomepageSection;
import com.salesmanager.shop.model.storefront.hours.PersistableStoreBusinessHours;
import com.salesmanager.shop.model.storefront.settings.StorefrontSettings;
import com.salesmanager.shop.model.storefront.theme.PersistableStoreThemeConfig;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Reads and saves a store's theme, opening hours and home page sections for the admin. */
@Component
public class StorefrontSettingsFacade {

	private static final Pattern COLOR = Pattern.compile("#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})");
	private static final Pattern RADIUS = Pattern.compile("\\d{1,2}px");
	private static final Pattern FONT = Pattern.compile("[A-Za-z0-9 ,'\"-]{1,100}");
	private static final Pattern SECTION_TYPE = Pattern.compile("[A-Z][A-Z0-9_]{0,49}");
	private static final int SECTIONS_MAX = 30;
	private static final int CONFIGURATION_MAX = 10_000;
	private static final ObjectMapper JSON = new ObjectMapper();
	/** The types today's editor wrote, which a store may hold in any number. */
	private static final Set<String> LEGACY_TYPES = Set.of("HERO", "BANNER", "IMAGE", "OFFER", "FEATURES");

	private final MerchantStoreService merchantStoreService;
	private final StorefrontSectionValidator sectionValidator;

	public StorefrontSettingsFacade(MerchantStoreService merchantStoreService,
			StorefrontSectionValidator sectionValidator) {
		this.merchantStoreService = merchantStoreService;
		this.sectionValidator = sectionValidator;
	}

	@Transactional(readOnly = true)
	public StorefrontSettings get(String storeCode) {
		MerchantStore store = store(storeCode);
		StorefrontSettings settings = new StorefrontSettings();
		settings.setThemeConfig(theme(store.getThemeConfig()));
		settings.setBusinessHours(store.getBusinessHours().stream()
				.sorted(Comparator.comparing(StoreBusinessHours::getDayOfWeek))
				.map(StorefrontSettingsFacade::hours).toList());
		settings.setHomepageSections(store.getHomepageSections().stream()
				.sorted(Comparator.comparing(StoreHomepageSection::getDisplayOrder))
				.map(StorefrontSettingsFacade::section).toList());
		return settings;
	}

	/**
	 * Saves the theme and replaces the hours and sections. Answers 400 with the first problem found,
	 * and saves nothing then. A theme left out stays as it is; custom CSS is never changed here.
	 */
	@Transactional
	public void save(String storeCode, StorefrontSettings settings) {
		if (settings == null || settings.getBusinessHours() == null || settings.getHomepageSections() == null) {
			throw invalid("Send the business hours and the home page sections.");
		}
		check(settings.getThemeConfig());
		checkHours(settings.getBusinessHours());
		checkSections(settings.getHomepageSections());

		MerchantStore store = store(storeCode);
		// the new editor's sections (settings version 1): typed checks per section (storefront plan §7.5)
		sectionValidator.check(settings.getHomepageSections(), store);
		if (settings.getThemeConfig() != null) {
			apply(store, settings.getThemeConfig());
		}
		replaceHours(store, settings.getBusinessHours());
		replaceSections(store, settings.getHomepageSections());
		try {
			merchantStoreService.update(store);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Could not save the storefront settings", e);
		}
	}

	private MerchantStore store(String code) {
		try {
			return merchantStoreService.getByCode(code);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException("Could not read store " + code, e);
		}
	}

	private static void apply(MerchantStore store, PersistableStoreThemeConfig source) {
		StoreThemeConfig theme = store.getThemeConfig();
		if (theme == null) {
			theme = new StoreThemeConfig();
			theme.setMerchantStore(store);
			store.setThemeConfig(theme);
		}
		theme.setThemeName(source.getThemeName());
		theme.setPrimaryColor(StringUtils.trimToNull(source.getPrimaryColor()));
		theme.setSecondaryColor(StringUtils.trimToNull(source.getSecondaryColor()));
		theme.setAccentColor(StringUtils.trimToNull(source.getAccentColor()));
		theme.setBackgroundColor(StringUtils.trimToNull(source.getBackgroundColor()));
		theme.setTextColor(StringUtils.trimToNull(source.getTextColor()));
		theme.setFontFamily(StringUtils.trimToNull(source.getFontFamily()));
		theme.setBorderRadius(StringUtils.trimToNull(source.getBorderRadius()));
		theme.setButtonStyle(source.getButtonStyle());
		theme.setCardStyle(source.getCardStyle());
		theme.setHeaderStyle(source.getHeaderStyle());
		theme.setFooterStyle(source.getFooterStyle());
	}

	private static void replaceHours(MerchantStore store, List<PersistableStoreBusinessHours> sources) {
		Set<StoreBusinessHours> fresh = new LinkedHashSet<>();
		for (PersistableStoreBusinessHours source : sources) {
			StoreBusinessHours hours = new StoreBusinessHours();
			hours.setMerchantStore(store);
			hours.setDayOfWeek(source.getDayOfWeek());
			boolean timed = !source.isClosed() && !source.isTwentyFourHours();
			hours.setOpeningTime(timed ? source.getOpeningTime() : null);
			hours.setClosingTime(timed ? source.getClosingTime() : null);
			hours.setClosed(source.isClosed());
			hours.setTwentyFourHours(source.isTwentyFourHours());
			fresh.add(hours);
		}
		store.getBusinessHours().clear();
		store.getBusinessHours().addAll(fresh);
	}

	private static void replaceSections(MerchantStore store, List<PersistableStoreHomepageSection> sources) {
		Set<StoreHomepageSection> fresh = new LinkedHashSet<>();
		for (PersistableStoreHomepageSection source : sources) {
			StoreHomepageSection section = new StoreHomepageSection();
			section.setMerchantStore(store);
			section.setSectionType(source.getSectionType());
			section.setTitle(StringUtils.trimToNull(source.getTitle()));
			section.setSubtitle(StringUtils.trimToNull(source.getSubtitle()));
			section.setImageUrl(StringUtils.trimToNull(source.getImageUrl()));
			section.setConfiguration(StringUtils.trimToNull(source.getConfiguration()));
			section.setDisplayOrder(source.getDisplayOrder() == null ? fresh.size() : source.getDisplayOrder());
			section.setActive(source.isActive());
			fresh.add(section);
		}
		// A stored section of a type this server does not know (written by a newer build) is kept,
		// so an older admin cannot delete it by saving.
		List<StoreHomepageSection> kept = store.getHomepageSections().stream()
				.filter(section -> !StorefrontSectionValidator.isKnownType(section.getSectionType())
						&& !LEGACY_TYPES.contains(section.getSectionType())
						&& sources.stream().noneMatch(s -> section.getSectionType().equals(s.getSectionType())))
				.toList();
		store.getHomepageSections().clear();
		store.getHomepageSections().addAll(fresh);
		store.getHomepageSections().addAll(kept);
	}

	private static void check(PersistableStoreThemeConfig theme) {
		if (theme == null) {
			return;
		}
		matches(theme.getPrimaryColor(), COLOR, "The primary colour must look like #0F766E.");
		matches(theme.getSecondaryColor(), COLOR, "The secondary colour must look like #0EA5E9.");
		matches(theme.getAccentColor(), COLOR, "The accent colour must look like #ECFEFF.");
		matches(theme.getBackgroundColor(), COLOR, "The background colour must look like #FFFFFF.");
		matches(theme.getTextColor(), COLOR, "The text colour must look like #134E4A.");
		matches(theme.getFontFamily(), FONT, "The font can use letters, numbers, spaces, commas and quotes only.");
		matches(theme.getBorderRadius(), RADIUS, "The corner radius must look like 12px.");
	}

	private static void matches(String value, Pattern pattern, String message) {
		if (StringUtils.isNotBlank(value) && !pattern.matcher(value.trim()).matches()) {
			throw invalid(message);
		}
	}

	private static void checkHours(List<PersistableStoreBusinessHours> hours) {
		Set<Integer> days = new HashSet<>();
		for (PersistableStoreBusinessHours day : hours) {
			if (day == null || day.getDayOfWeek() == null || day.getDayOfWeek() < 1 || day.getDayOfWeek() > 7) {
				throw invalid("The day of the week runs from 1 (Monday) to 7 (Sunday).");
			}
			if (!days.add(day.getDayOfWeek())) {
				throw invalid("Each day can be listed once.");
			}
			if (day.isClosed() || day.isTwentyFourHours()) {
				if (day.isClosed() && day.isTwentyFourHours()) {
					throw invalid("A day cannot be both closed and open 24 hours.");
				}
				continue;
			}
			// closing before opening is allowed: the store stays open past midnight
			if (day.getOpeningTime() == null || day.getClosingTime() == null
					|| day.getOpeningTime().equals(day.getClosingTime())) {
				throw invalid("Each open day needs different opening and closing times.");
			}
		}
	}

	private static void checkSections(List<PersistableStoreHomepageSection> sections) {
		if (sections.size() > SECTIONS_MAX) {
			throw invalid("A home page can have at most " + SECTIONS_MAX + " sections.");
		}
		for (PersistableStoreHomepageSection section : new ArrayList<>(sections)) {
			if (section == null || section.getSectionType() == null
					|| !SECTION_TYPE.matcher(section.getSectionType()).matches()) {
				throw invalid("Each section needs a type such as HERO or BANNER.");
			}
			length(section.getTitle(), 255, "A section title");
			length(section.getSubtitle(), 500, "A section subtitle");
			length(section.getImageUrl(), 500, "An image address");
			length(section.getConfiguration(), CONFIGURATION_MAX, "A section's settings");
			checkImage(section.getImageUrl());
			checkJson(section.getConfiguration());
		}
	}

	private static void length(String value, int max, String label) {
		if (value != null && value.length() > max) {
			throw invalid(label + " can have at most " + max + " characters.");
		}
	}

	private static void checkImage(String value) {
		if (StringUtils.isBlank(value)) {
			return;
		}
		String scheme;
		try {
			scheme = URI.create(value.trim()).getScheme();
		} catch (IllegalArgumentException e) {
			throw invalid("An image address is not a valid web address.");
		}
		if (scheme != null && !scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http")) {
			throw invalid("An image address must start with https://.");
		}
	}

	private static void checkJson(String value) {
		if (StringUtils.isBlank(value)) {
			return;
		}
		try {
			if (!JSON.readTree(value).isObject()) {
				throw invalid("A section's settings must be a JSON object.");
			}
		} catch (JacksonException e) {
			throw invalid("A section's settings must be a JSON object.");
		}
	}

	private static PersistableStoreThemeConfig theme(StoreThemeConfig source) {
		if (source == null) {
			return null;
		}
		PersistableStoreThemeConfig theme = new PersistableStoreThemeConfig();
		theme.setThemeName(source.getThemeName());
		theme.setPrimaryColor(source.getPrimaryColor());
		theme.setSecondaryColor(source.getSecondaryColor());
		theme.setAccentColor(source.getAccentColor());
		theme.setBackgroundColor(source.getBackgroundColor());
		theme.setTextColor(source.getTextColor());
		theme.setFontFamily(source.getFontFamily());
		theme.setBorderRadius(source.getBorderRadius());
		theme.setButtonStyle(source.getButtonStyle());
		theme.setCardStyle(source.getCardStyle());
		theme.setHeaderStyle(source.getHeaderStyle());
		theme.setFooterStyle(source.getFooterStyle());
		return theme;
	}

	private static PersistableStoreBusinessHours hours(StoreBusinessHours source) {
		PersistableStoreBusinessHours hours = new PersistableStoreBusinessHours();
		hours.setDayOfWeek(source.getDayOfWeek());
		hours.setOpeningTime(source.getOpeningTime());
		hours.setClosingTime(source.getClosingTime());
		hours.setClosed(source.isClosed());
		hours.setTwentyFourHours(source.isTwentyFourHours());
		return hours;
	}

	private static PersistableStoreHomepageSection section(StoreHomepageSection source) {
		PersistableStoreHomepageSection section = new PersistableStoreHomepageSection();
		section.setSectionType(source.getSectionType());
		section.setTitle(source.getTitle());
		section.setSubtitle(source.getSubtitle());
		section.setImageUrl(source.getImageUrl());
		section.setConfiguration(source.getConfiguration());
		section.setDisplayOrder(source.getDisplayOrder());
		section.setActive(source.isActive());
		return section;
	}

	private static ServiceRuntimeException invalid(String message) {
		return new ServiceRuntimeException("400", message);
	}
}
