package com.lylac.erp.reports.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.dashboard.application.DashboardWidget;
import com.lylac.erp.dashboard.application.DashboardWidgetProvider;
import com.lylac.erp.entitlement.application.EntitlementService;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.reports.infrastructure.ReportQuery;
import com.lylac.erp.sales.application.CustomerService;
import com.lylac.erp.purchasing.application.SupplierService;

/**
 * Dashboard figures from the reports (plan V10.4): each shows only when the user holds its
 * permission and the business's plan includes its feature.
 */
@Component
public class ReportWidgets implements DashboardWidgetProvider {

	private final ReportQuery query;
	private final EntitlementService entitlements;
	private final CustomerService customers;
	private final SupplierService suppliers;

	public ReportWidgets(ReportQuery query, EntitlementService entitlements, CustomerService customers,
			SupplierService suppliers) {
		this.query = query;
		this.entitlements = entitlements;
		this.customers = customers;
		this.suppliers = suppliers;
	}

	@Override
	public List<DashboardWidget> widgets(ErpContext c) {
		List<DashboardWidget> out = new ArrayList<>();
		if (c.branchId() == null) {
			return out;
		}
		Set<String> features = entitlements.features(c.businessId());
		LocalDate today = LocalDate.now();
		if (features.contains(ErpFeatures.SALES) && c.has(ErpPermissions.SALES_VIEW)) {
			out.add(new DashboardWidget("SALES_TODAY", query.salesTotal(c.businessId(), c.branchId(), today, today), true, 100));
			out.add(new DashboardWidget("SALES_MONTH",
					query.salesTotal(c.businessId(), c.branchId(), today.withDayOfMonth(1), today), true, 110));
		}
		if (features.contains(ErpFeatures.INVENTORY) && c.has(ErpPermissions.INVENTORY_VIEW)) {
			out.add(new DashboardWidget("STOCK_VALUE", query.stockValue(c.businessId(), c.branchId()), true, 200));
			out.add(new DashboardWidget("LOW_STOCK",
					BigDecimal.valueOf(query.lowStock(c.businessId(), c.branchId()).size()), false, 210));
		}
		if (features.contains(ErpFeatures.PAYMENTS) && c.has(ErpPermissions.PAYMENTS_VIEW)) {
			out.add(new DashboardWidget("RECEIVABLES", positive(customers.balances(c.businessId()).values()), true, 300));
			out.add(new DashboardWidget("PAYABLES", positive(suppliers.balances(c.businessId()).values()), true, 310));
		}
		return out;
	}

	private static BigDecimal positive(java.util.Collection<BigDecimal> values) {
		return values.stream().filter(v -> v.signum() > 0).reduce(BigDecimal.ZERO, BigDecimal::add);
	}
}
