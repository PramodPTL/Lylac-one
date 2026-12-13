package com.salesmanager.core.business.modules.cms.impl;

import org.infinispan.manager.EmbeddedCacheManager;

public interface CacheManager extends CMSManager {

  EmbeddedCacheManager getManager();

  /**
   * The CMS tree of this cache, or null when the cache could not be started.
   * (Infinispan 9.4 returned an infinispan-tree {@code TreeCache}; see {@link CmsTree}.)
   */
  CmsTree getTreeCache();

  /** Name of the Infinispan cache (StoreRepository, FilesRepository, DownlaodRepository). */
  String getCacheName();

}
