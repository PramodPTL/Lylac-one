package com.salesmanager.shop.model.storefront.directory;

import java.io.Serializable;

/** Whether a pharmacy agreed to be listed; {@code since} (when it did) is null when it did not. */
public record DirectoryListing(Boolean listed, String since) implements Serializable {
}
