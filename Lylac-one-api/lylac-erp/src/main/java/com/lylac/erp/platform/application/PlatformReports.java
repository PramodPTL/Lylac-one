package com.lylac.erp.platform.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.platform.infrastructure.PlatformQueries;
import com.salesmanager.core.model.merchant.MerchantStore;

/** Platform reports (plan V11.3): the pharmacies on the ERP, without any of their figures. */
@Service
public class PlatformReports {

	/** A drug licence ending within this many days is flagged. */
	static final int LICENSE_ALERT_DAYS = 60;

	private final PlatformQueries queries;
	private final PlatformAccess access;

	public PlatformReports(PlatformQueries queries, PlatformAccess access) {
		this.queries = queries;
		this.access = access;
	}

	@Transactional(readOnly = true)
	public List<Map<String, Object>> businesses() {
		access.require(PlatformPermissions.REPORTS_VIEW);
		return queries.businesses();
	}

	/** The platform at a glance: online orders today, and each pharmacy store with its licence and last sign-in. */
	@Transactional(readOnly = true)
	public Map<String, Object> overview() {
		access.require(PlatformPermissions.REPORTS_VIEW);
		LocalDate today = LocalDate.now();
		return Map.of("ordersToday", queries.ordersPlaced(today), "licenseAlertDays", LICENSE_ALERT_DAYS,
				"stores", queries.stores(MerchantStore.DEFAULT_STORE, today, LICENSE_ALERT_DAYS));
	}
}
