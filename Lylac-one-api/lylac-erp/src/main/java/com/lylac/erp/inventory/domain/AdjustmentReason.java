package com.lylac.erp.inventory.domain;

/** Why a batch's stock was corrected by hand; the label is what the movement ledger shows. */
public enum AdjustmentReason {
	DAMAGE("Damaged"), COUNT_CORRECTION("Count correction"), EXPIRED("Expired"), LOST("Lost"), STOLEN("Stolen"),
	OTHER("Other");

	private final String label;

	AdjustmentReason(String label) {
		this.label = label;
	}

	/** The reason as the ledger keeps it, with the note when there is one. */
	public String with(String note) {
		return note == null || note.isBlank() ? label : label + ": " + note.trim();
	}
}
