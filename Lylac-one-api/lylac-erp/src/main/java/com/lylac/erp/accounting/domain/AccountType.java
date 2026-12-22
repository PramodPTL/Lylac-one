package com.lylac.erp.accounting.domain;

/** The five account classes of double entry. Assets and expenses grow with debits; the others with credits. */
public enum AccountType {
	ASSET, LIABILITY, EQUITY, INCOME, EXPENSE;

	public boolean debitNature() {
		return this == ASSET || this == EXPENSE;
	}
}
