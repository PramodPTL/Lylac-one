package com.lylac.erp.access.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Permission catalogue of the pharmacy ERP (plan V1.5). Codes are stored in erp_role_permission.
 * Platform permissions stay on Shopizer groups (decision D9).
 */
public final class ErpPermissions {

	public static final String DASHBOARD_VIEW = "dashboard.view";
	public static final String BRANCHES_MANAGE = "branches.manage";
	public static final String EMPLOYEES_MANAGE = "employees.manage";
	public static final String ROLES_MANAGE = "roles.manage";
	public static final String CONFIG_MANAGE = "config.manage";
	public static final String AUDIT_VIEW = "audit.view";

	public static final String INVENTORY_VIEW = "inventory.view";
	public static final String INVENTORY_ADJUST = "inventory.adjust";
	public static final String INVENTORY_COUNT = "inventory.count";
	public static final String INVENTORY_APPROVE = "inventory.approve";
	public static final String PRODUCTS_MANAGE = "products.manage";

	public static final String ACCOUNTING_VIEW = "accounting.view";
	public static final String ACCOUNTING_JOURNAL = "accounting.journal";
	public static final String ACCOUNTING_PERIODS = "accounting.periods";
	public static final String ACCOUNTING_ACCOUNTS = "accounting.accounts";

	public static final String GST_VIEW = "gst.view";
	public static final String GST_MANAGE = "gst.manage";

	public static final String PURCHASING_VIEW = "purchasing.view";
	public static final String PURCHASING_MANAGE = "purchasing.manage";
	public static final String SUPPLIERS_MANAGE = "suppliers.manage";

	public static final String POS_SELL = "pos.sell";
	public static final String SALES_VIEW = "sales.view";
	public static final String SALES_RETURN = "sales.return";
	public static final String SALES_DISCOUNT_OVERRIDE = "sales.discount.override";
	public static final String CUSTOMERS_MANAGE = "customers.manage";
	public static final String CUSTOMERS_CREDIT = "customers.credit";

	public static final String PAYMENTS_VIEW = "payments.view";
	public static final String PAYMENTS_MANAGE = "payments.manage";
	public static final String CASH_CLOSE = "cash.close";
	public static final String EXPENSES_MANAGE = "expenses.manage";

	public static final String REPORTS_VIEW = "reports.view";
	public static final String REPORTS_EXPORT = "reports.export";
	public static final String DOCUMENTS_VIEW = "documents.view";
	public static final String IMPORT_MANAGE = "import.manage";

	/** Every permission, with the module it belongs to, in display order. */
	public static final Map<String, String> CATALOGUE;

	static {
		Map<String, String> c = new LinkedHashMap<>();
		for (String p : List.of(DASHBOARD_VIEW, BRANCHES_MANAGE, EMPLOYEES_MANAGE, ROLES_MANAGE, CONFIG_MANAGE,
				AUDIT_VIEW)) {
			c.put(p, "foundation");
		}
		for (String p : List.of(INVENTORY_VIEW, INVENTORY_ADJUST, INVENTORY_COUNT, INVENTORY_APPROVE, PRODUCTS_MANAGE)) {
			c.put(p, "inventory");
		}
		for (String p : List.of(ACCOUNTING_VIEW, ACCOUNTING_JOURNAL, ACCOUNTING_PERIODS, ACCOUNTING_ACCOUNTS)) {
			c.put(p, "accounting");
		}
		for (String p : List.of(GST_VIEW, GST_MANAGE)) {
			c.put(p, "gst");
		}
		for (String p : List.of(PURCHASING_VIEW, PURCHASING_MANAGE, SUPPLIERS_MANAGE)) {
			c.put(p, "purchasing");
		}
		for (String p : List.of(POS_SELL, SALES_VIEW, SALES_RETURN, SALES_DISCOUNT_OVERRIDE, CUSTOMERS_MANAGE,
				CUSTOMERS_CREDIT)) {
			c.put(p, "sales");
		}
		for (String p : List.of(PAYMENTS_VIEW, PAYMENTS_MANAGE, CASH_CLOSE, EXPENSES_MANAGE)) {
			c.put(p, "payments");
		}
		for (String p : List.of(REPORTS_VIEW, REPORTS_EXPORT, DOCUMENTS_VIEW, IMPORT_MANAGE)) {
			c.put(p, "reports");
		}
		CATALOGUE = Map.copyOf(c);
	}

	/** Default permissions of the seeded system roles (plan V1.5). Owner holds every permission. */
	public static final Map<String, Set<String>> SYSTEM_ROLES = Map.of(
			"MANAGER", Set.of(DASHBOARD_VIEW, BRANCHES_MANAGE, EMPLOYEES_MANAGE, AUDIT_VIEW, INVENTORY_VIEW,
					INVENTORY_ADJUST, INVENTORY_COUNT, INVENTORY_APPROVE, PRODUCTS_MANAGE, ACCOUNTING_VIEW,
					ACCOUNTING_JOURNAL, GST_VIEW, PURCHASING_VIEW, PURCHASING_MANAGE, SUPPLIERS_MANAGE, POS_SELL,
					SALES_VIEW, SALES_RETURN, SALES_DISCOUNT_OVERRIDE, CUSTOMERS_MANAGE, CUSTOMERS_CREDIT,
					PAYMENTS_VIEW, PAYMENTS_MANAGE, CASH_CLOSE, EXPENSES_MANAGE, REPORTS_VIEW, REPORTS_EXPORT,
					DOCUMENTS_VIEW, IMPORT_MANAGE),
			"PHARMACIST", Set.of(DASHBOARD_VIEW, INVENTORY_VIEW, INVENTORY_ADJUST, INVENTORY_COUNT, PURCHASING_VIEW,
					PURCHASING_MANAGE, POS_SELL, SALES_VIEW, SALES_RETURN, CUSTOMERS_MANAGE, GST_VIEW, REPORTS_VIEW,
					DOCUMENTS_VIEW),
			"CASHIER", Set.of(DASHBOARD_VIEW, INVENTORY_VIEW, POS_SELL, SALES_VIEW, CUSTOMERS_MANAGE, PAYMENTS_VIEW,
					CASH_CLOSE, DOCUMENTS_VIEW));

	private ErpPermissions() {
	}
}
