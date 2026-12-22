package com.lylac.erp.dashboard.application;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;

import com.lylac.erp.access.application.EmployeeDirectory;
import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContext;

@Component
public class FoundationWidgets implements DashboardWidgetProvider {

	private final EmployeeDirectory directory;

	public FoundationWidgets(EmployeeDirectory directory) {
		this.directory = directory;
	}

	@Override
	public List<DashboardWidget> widgets(ErpContext c) {
		if (!c.has(ErpPermissions.EMPLOYEES_MANAGE)) {
			return List.of(new DashboardWidget("BRANCHES", BigDecimal.valueOf(c.branchIds().size()), false, 900));
		}
		return List.of(new DashboardWidget("BRANCHES", BigDecimal.valueOf(c.branchIds().size()), false, 900),
				new DashboardWidget("EMPLOYEES", BigDecimal.valueOf(directory.employees(c.businessId()).size()), false,
						910));
	}
}
