package com.lylac.erp.audit.domain;

import java.util.Arrays;
import java.util.List;

/**
 * The part of the ERP an audit record belongs to, worked out from the kind of record it is about: the parts
 * of the ERP menu. A kind that is not named here is in {@link #OTHER}, so no record is ever left out.
 */
public enum AuditModule {
	ACCOUNTING("Account", "AccountingPeriod", "JournalEntry", "PostingRule"),
	DOCUMENTS("Document"),
	EMPLOYEES("Employee", "ErpRole", "UserBranchRole", "SignIn"),
	GST("GstRate"),
	IMPORTS("ImportJob"),
	INVENTORY("InventoryBatch", "StockCount"),
	MONEY("Payment", "CashBankAccount", "CashTransfer", "Expense", "RecurringExpense"),
	PRODUCTS("Product", "ProductProfile", "ProductUnit", "GlobalProduct"),
	PURCHASING("Supplier", "PurchaseInvoice", "PurchaseReturn", "ExpiryReturn"),
	REPORTS("ReportExport"),
	SALES("SalesInvoice", "SalesReturn", "PosSession", "CustomerAccount"),
	SETTINGS("Business", "BusinessSettings", "Branch", "SupportGrant", "SupportRead"),
	OTHER;

	private final List<String> entityTypes;

	AuditModule(String... entityTypes) {
		this.entityTypes = List.of(entityTypes);
	}

	public List<String> entityTypes() {
		return entityTypes;
	}

	public static AuditModule of(String entityType) {
		return Arrays.stream(values()).filter(m -> m.entityTypes.contains(entityType)).findFirst().orElse(OTHER);
	}
}
