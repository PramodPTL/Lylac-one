package com.salesmanager.shop.model.store;

/** Whether a store web address name can be used. {@code problem} is null when it can. */
public record ReadableSlugAvailability(String slug, boolean available, String problem) {
}
