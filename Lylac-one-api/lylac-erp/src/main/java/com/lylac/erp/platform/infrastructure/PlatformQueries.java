package com.lylac.erp.platform.infrastructure;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Platform-wide reads (plan V11.3): who the platform users are, and how many pharmacies use the ERP.
 * No query here reads a pharmacy's money, stock or customers.
 */
@Component
public class PlatformQueries {

	private final JdbcTemplate jdbc;

	public PlatformQueries(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Platform users: SUPERADMIN admin users, oldest first. */
	public List<Map<String, Object>> platformUsers() {
		return jdbc.queryForList("""
				select u.user_id, u.admin_name, u.active from salesmanager.users u
				join salesmanager.user_group ug on ug.user_id = u.user_id
				join salesmanager.sm_group g on g.group_id = ug.group_id
				where g.group_name = 'SUPERADMIN' order by u.user_id
				""");
	}

	public boolean isPlatformUser(Long userId) {
		return platformUsers().stream().anyMatch(r -> ((Number) r.get("user_id")).longValue() == userId);
	}

	/** The first platform user (the installation's own admin), who holds every platform permission. */
	public Long firstPlatformUser() {
		return platformUsers().stream().map(r -> ((Number) r.get("user_id")).longValue()).findFirst().orElse(null);
	}

	/** Pharmacies by state of their ERP: activated businesses, their branches, and plan features in use. */
	public List<Map<String, Object>> businesses() {
		return jdbc.queryForList("""
				select s.business_id, s.legal_name, s.gst_scheme, s.state_code, s.created_at as activated_at,
				       (select count(*) from lylac_erp.erp_branch b where b.business_id = s.business_id and b.active) as branches,
				       exists (select 1 from lylac_erp.erp_support_grant g where g.business_id = s.business_id
				               and g.revoked_at is null and g.expires_at > now()) as support_open
				from lylac_erp.erp_business_settings s order by s.business_id
				""");
	}
}
