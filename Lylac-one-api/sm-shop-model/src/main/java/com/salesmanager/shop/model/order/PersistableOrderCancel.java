package com.salesmanager.shop.model.order;

import java.io.Serializable;

/**
 * A customer's request to cancel their own order (customer frontend 4.3, decision D8): an optional
 * reason code from the short list (ORDERED_BY_MISTAKE, CHANGED_MIND, DELIVERY_TOO_SLOW,
 * FOUND_ELSEWHERE, OTHER) and, with OTHER, an optional note of at most 200 characters.
 */
public class PersistableOrderCancel implements Serializable {

	private static final long serialVersionUID = 1L;

	private String reason;
	private String note;

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public String getNote() {
		return note;
	}

	public void setNote(String note) {
		this.note = note;
	}
}
