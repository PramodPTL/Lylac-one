package com.lylac.erp.inventory.domain;

/** Every reason stock can change (plan V2.5). No stock changes without one of these (baseline 13.2). */
public enum MovementType {
	OPENING, RECEIPT, ISSUE, ADJUSTMENT, TRANSFER_OUT, TRANSFER_IN, RESERVE, RELEASE, SALE, PURCHASE_RETURN,
	CUSTOMER_RETURN, RESTOCK, EXPIRY_WRITE_OFF, WRITE_OFF
}
