package com.salesmanager.shop.model.storefront.directory;

import java.io.Serializable;
import java.util.List;

/** One page of pharmacies (ADR 0050). */
public record ReadableDirectoryStoreList(List<ReadableDirectoryStore> stores, long recordsTotal, int totalPages)
		implements Serializable {
}
