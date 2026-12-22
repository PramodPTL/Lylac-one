package com.lylac.erp.entitlement.domain;

import java.util.List;

/** Features a plan can include (plan V1.6). The single seeded plan "ERP_ALL" includes all of them (decision D4). */
public final class ErpFeatures {

	public static final String INVENTORY = "inventory";
	public static final String ACCOUNTING = "accounting";
	public static final String GST = "gst";
	public static final String PURCHASING = "purchasing";
	public static final String SALES = "sales";
	public static final String PAYMENTS = "payments";
	public static final String EXPENSES = "expenses";
	public static final String REPORTS = "reports";
	public static final String DOCUMENTS = "documents";
	public static final String IMPORT = "import";
	public static final String EMPLOYEES = "employees";

	public static final List<String> ALL = List.of(INVENTORY, ACCOUNTING, GST, PURCHASING, SALES, PAYMENTS, EXPENSES,
			REPORTS, DOCUMENTS, IMPORT, EMPLOYEES);

	public static final String DEFAULT_PLAN = "ERP_ALL";

	private ErpFeatures() {
	}
}
