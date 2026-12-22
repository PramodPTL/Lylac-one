package com.lylac.erp.dashboard.api;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.dashboard.application.DashboardWidget;
import com.lylac.erp.dashboard.application.DashboardWidgetProvider;

/** ERP dashboard figures, from every module's provider (plan V1.11, V10.4). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/dashboard")
@RequiresErpPermission(ErpPermissions.DASHBOARD_VIEW)
public class DashboardApi {

	private final List<DashboardWidgetProvider> providers;

	public DashboardApi(List<DashboardWidgetProvider> providers) {
		this.providers = providers;
	}

	@GetMapping
	public Map<String, Object> dashboard() {
		ErpContext c = ErpContextHolder.current();
		List<DashboardWidget> widgets = new ArrayList<>();
		providers.forEach(p -> widgets.addAll(p.widgets(c)));
		widgets.sort(Comparator.comparingInt(DashboardWidget::order));
		return Map.of("branchId", c.branchId(), "widgets", widgets);
	}
}
