package com.lylac.erp.inventory.domain;

/** Only ACTIVE, unexpired batches can be sold or reserved (baseline 13.6, plan V2.6). */
public enum BatchStatus {
	ACTIVE, QUARANTINED, RECALLED, WRITTEN_OFF
}
