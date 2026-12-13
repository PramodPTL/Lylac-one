package com.salesmanager.core.business.configuration;

import java.util.concurrent.TimeUnit;

import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * Spring cache on Caffeine (replaces Ehcache 2, stack modernization Q7).
 * The cache names and limits are the ones of the former {@code spring/ehcache.xml}.
 * Hibernate second-level cache is not used.
 */
@Configuration
public class CacheConfiguration {

	/** Cache used by {@link com.salesmanager.core.business.utils.CacheUtils}. */
	public static final String OBJECT_CACHE = "com.shopizer.OBJECT_CACHE";

	@Bean(name = "serviceCacheManager")
	public CaffeineCacheManager serviceCacheManager() {
		CaffeineCacheManager manager = new CaffeineCacheManager();
		// ehcache defaultCache: 10000 entries, 120 s idle / 120 s live (used for caches not listed below)
		manager.setCaffeine(Caffeine.newBuilder()
				.maximumSize(10000)
				.expireAfterAccess(120, TimeUnit.SECONDS)
				.expireAfterWrite(120, TimeUnit.SECONDS));
		manager.registerCustomCache(OBJECT_CACHE, Caffeine.newBuilder()
				.maximumSize(10000)
				.expireAfterAccess(1200, TimeUnit.SECONDS)
				.expireAfterWrite(1200, TimeUnit.SECONDS)
				.build());
		// named caches without expiry, only a size limit
		manager.registerCustomCache("store", Caffeine.newBuilder().maximumSize(1000).build());
		manager.registerCustomCache("countriesMap", Caffeine.newBuilder().maximumSize(500).build());
		manager.registerCustomCache("countrByCode", Caffeine.newBuilder().maximumSize(300).build());
		manager.registerCustomCache("zoneByCode", Caffeine.newBuilder().maximumSize(800).build());
		manager.registerCustomCache("languageByCode", Caffeine.newBuilder().maximumSize(50).build());
		return manager;
	}


}
