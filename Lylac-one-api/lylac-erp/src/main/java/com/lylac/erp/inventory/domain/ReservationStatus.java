package com.lylac.erp.inventory.domain;

public enum ReservationStatus {
	/** Holds stock; expires at expiresAt unless confirmed (expiresAt null). */
	ACTIVE,
	/** Turned into a sale at fulfilment. */
	CONSUMED,
	/** Given back: order rejected, cancelled or reservation timed out. */
	RELEASED
}
