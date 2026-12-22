package com.lylac.erp.dashboard.application;

import java.util.List;

import com.lylac.erp.common.context.ErpContext;

/**
 * A module's dashboard figures. Each provider returns only figures the context's user may see
 * (permission and plan feature), so the dashboard respects both (plan V10.4).
 */
public interface DashboardWidgetProvider {

	List<DashboardWidget> widgets(ErpContext context);
}
