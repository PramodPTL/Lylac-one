package com.lylac.erp.organisation.application;

/**
 * Per-module setup run when a business activates the ERP, synchronously and inside the activation
 * transaction (a module's books, for example). Spring application events are not used for this:
 * Shopizer's event multicaster delivers them on another thread, outside the transaction.
 */
public interface BusinessSetup {

	void onActivated(Integer businessId);

	/** After the business's settings change (for example its GST scheme), in the same transaction. */
	default void onSettingsChanged(Integer businessId) {
	}
}
