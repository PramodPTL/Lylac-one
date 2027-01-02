package com.lylac.erp.platform.application;

import java.util.LinkedHashMap;
import java.util.Map;

/** The platform permission set (plan V11.3), separate from the pharmacy RBAC catalogue. */
public final class PlatformPermissions {

	public static final String BOOKS_VIEW = "platform.books.view";
	public static final String BOOKS_POST = "platform.books.post";
	public static final String REPORTS_VIEW = "platform.reports.view";
	public static final String SUPPORT_READ = "platform.support.read";
	public static final String PERMISSIONS_MANAGE = "platform.permissions.manage";
	/** Edit the one list of GST tax classes and their rates (GST fix plan phase 2, ADR 0054). */
	public static final String TAX_CLASSES_MANAGE = "platform.taxclasses.manage";

	/** Write the shared medicine list (docs/v2/medicine-list-plan.md). */
	public static final String PRODUCTS_MANAGE = "platform.products.manage";

	public static final Map<String, String> CATALOGUE = new LinkedHashMap<>();

	static {
		CATALOGUE.put(BOOKS_VIEW, "Read Lylac-One's own books");
		CATALOGUE.put(BOOKS_POST, "Post journal entries in Lylac-One's own books");
		CATALOGUE.put(REPORTS_VIEW, "See the platform reports");
		CATALOGUE.put(SUPPORT_READ, "Read a pharmacy's books while the pharmacy has granted support access");
		CATALOGUE.put(PERMISSIONS_MANAGE, "Give and take platform permissions");
		CATALOGUE.put(TAX_CLASSES_MANAGE, "Edit the GST tax classes and their rates for every pharmacy");
		CATALOGUE.put(PRODUCTS_MANAGE, "Write the medicine list every pharmacy adds products from");
	}

	private PlatformPermissions() {
	}
}
