package com.salesmanager.core.business.modules.cms.impl;

import org.infinispan.Cache;
import org.infinispan.configuration.cache.Configuration;
import org.infinispan.configuration.cache.ConfigurationBuilder;
import org.infinispan.manager.EmbeddedCacheManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class CacheManagerImpl implements CacheManager {

  private static final Logger LOGGER = LoggerFactory.getLogger(CacheManagerImpl.class);

  protected String location = null;

  private String cacheName = null;

  private CmsTree treeCache = null;

  /**
   * Starts the named cache with a soft-index file store (the Infinispan 16 default file store)
   * under the configured location: {@code <location>/<namedCache>/data} and
   * {@code <location>/<namedCache>/index}. Infinispan 9.4 used a single-file store,
   * {@code <location>/<namedCache>.dat}, which Infinispan 16 cannot read; that file is left in
   * place for the one-off export (tools/files-migration).
   *
   * As before, a failure is logged and leaves {@link #getTreeCache()} null, so the file managers
   * answer with a ServiceException.
   */
  protected void init(String namedCache, String locationFolder) {

    try {

      this.location = locationFolder;
      this.cacheName = namedCache;

      VendorCacheManager manager = VendorCacheManager.getInstance();

      if (manager == null || manager.getManager() == null) {
        LOGGER.error("CacheManager is null");
        return;
      }

      Configuration config = new ConfigurationBuilder()
          .persistence().passivation(false)
          .addSoftIndexFileStore()
          .segmented(false)
          .dataLocation(location)
          .indexLocation(location)
          .async().enable()
          .preload(false).shared(false)
          .build();

      // The vendor cache manager is one per JVM. A second Spring context in the same JVM (the
      // test suite starts several) finds the cache already defined; it then uses that cache
      // instead of failing and leaving the file managers without one.
      if (manager.getManager().getCacheConfiguration(namedCache) == null) {
        manager.getManager().defineConfiguration(namedCache, config);
      }

      final Cache<String, byte[]> cache = manager.getManager().getCache(namedCache);

      treeCache = new CmsTree(cache);

      LOGGER.debug("CMS started");

    } catch (Exception e) {
      LOGGER.error("Error while instantiating CmsImageFileManager", e);
    }

  }

  public EmbeddedCacheManager getManager() {
    return VendorCacheManager.getInstance().getManager();
  }

  public CmsTree getTreeCache() {
    return treeCache;
  }

  public String getCacheName() {
    return cacheName;
  }

}
