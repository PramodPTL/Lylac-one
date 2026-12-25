package com.salesmanager.core.business.services.storefront;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Storefront features that wait for outside approval (ADR 0044): offers (accountant and lawyer),
 * reviews (lawyer), articles (lawyer and a named medical reviewer) and the analytics counters
 * (lawyer). Each is off unless the server is started with its switch on, for example
 * {@code LYLAC_STOREFRONT_FEATURES_OFFERS=true}. While off, the backend refuses the feature's
 * routes and leaves it out of prices, and both frontends hide it.
 *
 * <p>Read from the Environment, not {@code @Value}: the legacy PropertyPlaceholderConfigurer of
 * shopizer-core-config.xml resolves {@code @Value} without the Spring Boot property sources, so a
 * switch set in the environment or a test's properties would be missed.
 */
@Component
public class StorefrontFeatures {

	private final Environment environment;

	public StorefrontFeatures(Environment environment) {
		this.environment = environment;
	}

	private boolean on(String feature) {
		return environment.getProperty("lylac.storefront.features." + feature, Boolean.class, Boolean.FALSE);
	}

	public boolean offers() {
		return on("offers");
	}

	public boolean reviews() {
		return on("reviews");
	}

	public boolean articles() {
		return on("articles");
	}

	public boolean analytics() {
		return on("analytics");
	}
}
