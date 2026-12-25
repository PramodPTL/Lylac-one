package com.lylac.erp.platform.infrastructure;

import java.sql.Date;
import java.time.LocalDate;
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

	/**
	 * Every pharmacy store, branches included, with its drug licence and the last sign-in of anyone in its
	 * business. The platform's own store and deleted stores are left out. No money, stock or customers.
	 */
	public List<Map<String, Object>> stores(String platformStoreCode, LocalDate today, int expiringDays) {
		return jdbc.queryForList("""
				with recursive tree as (
				    select m.merchant_id, m.merchant_id as business_id, m.store_name as business_name
				    from salesmanager.merchant_store m
				    where m.parent_id is null and m.deleted_at is null and m.store_code <> ?
				    union all
				    select c.merchant_id, t.business_id, t.business_name
				    from salesmanager.merchant_store c join tree t on c.parent_id = t.merchant_id
				    where c.deleted_at is null
				), sign_in as (
				    select e.business_id, max(e.occurred_at) as last_sign_in from lylac_erp.erp_audit_event e
				    where e.entity_type = 'SignIn' and e.action = 'SIGN_IN' group by e.business_id
				)
				select t.merchant_id as store_id, m.store_code, m.store_name, t.business_id, t.business_name,
				       t.merchant_id <> t.business_id as branch,
				       m.accepting_orders is not false as open_for_orders,
				       exists (select 1 from lylac_erp.erp_business_settings s where s.business_id = t.business_id) as erp_active,
				       nullif(trim(m.drug_license_number), '') as drug_license_number,
				       to_char(m.license_expiry_date, 'YYYY-MM-DD') as license_expiry_date,
				       m.license_expiry_date - ?::date as license_days_left,
				       case when nullif(trim(m.drug_license_number), '') is null or m.license_expiry_date is null then 'MISSING'
				            when m.license_expiry_date < ?::date then 'EXPIRED'
				            when m.license_expiry_date <= ?::date then 'EXPIRING'
				            else 'VALID' end as license_state,
				       i.last_sign_in
				from tree t join salesmanager.merchant_store m on m.merchant_id = t.merchant_id
				left join sign_in i on i.business_id = t.business_id
				order by m.license_expiry_date nulls last, t.merchant_id
				""", platformStoreCode, Date.valueOf(today), Date.valueOf(today), Date.valueOf(today.plusDays(expiringDays)));
	}

	/** Online orders placed on a day on the whole platform, cancelled ones left out: one count, never per pharmacy. */
	public long ordersPlaced(LocalDate day) {
		Long n = jdbc.queryForObject("select count(*) from salesmanager.orders where date_purchased = ? "
				+ "and order_status is distinct from 'CANCELED'", Long.class, Date.valueOf(day));
		return n == null ? 0 : n;
	}
}
