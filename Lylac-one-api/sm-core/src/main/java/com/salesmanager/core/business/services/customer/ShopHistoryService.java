package com.salesmanager.core.business.services.customer;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;

import com.salesmanager.core.model.customer.InteractionType;
import com.salesmanager.core.model.customer.ShopHistoryEntry;

/** A signed-in customer's recently visited stores (ADR 0025). */
public interface ShopHistoryService {

	/** A product view moves a store up at most this often. */
	Duration VIEW_COOLDOWN = Duration.ofMinutes(5);

	/** The latest stored time that an interaction of this type at {@code at} may overwrite. */
	static Instant notAfter(InteractionType type, Instant at) {
		return type == InteractionType.PRODUCT_VIEW ? at.minus(VIEW_COOLDOWN) : at;
	}

	/**
	 * Adds the store to the customer's history, or moves its time to {@code at} when the stored
	 * time is no later than {@code notAfter}; otherwise does nothing. Runs in its own
	 * transaction, so it cannot roll back the caller's work.
	 */
	void record(Long customerId, Integer merchantId, Instant at, Instant notAfter);

	/** The customer's stores, newest first, without hidden ones. {@code page} is zero-based. */
	Page<ShopHistoryEntry> list(Long customerId, int page, int count);

	/**
	 * The stores with these codes (any letter case), without hidden or unknown ones, in no
	 * particular order. No customer data is read.
	 */
	List<ShopHistoryEntry> findStores(Collection<String> codes);
}
