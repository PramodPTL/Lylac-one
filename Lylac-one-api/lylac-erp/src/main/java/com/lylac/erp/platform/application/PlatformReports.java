package com.lylac.erp.platform.application;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.platform.infrastructure.PlatformQueries;

/** Platform reports (plan V11.3): the pharmacies on the ERP, without any of their figures. */
@Service
public class PlatformReports {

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
}
