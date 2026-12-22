package com.lylac.erp.dashboard.application;

import java.math.BigDecimal;

/** One figure on the ERP dashboard (plan V10.4). key is a translation key suffix in the admin. */
public record DashboardWidget(String key, BigDecimal value, boolean money, int order) {
}
