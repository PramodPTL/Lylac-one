package com.lylac.erp.reports.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Read-only queries behind the operational reports (plan V10.1). Every query takes the business and,
 * for branch reports, the branch, so a report never reads another pharmacy's rows.
 */
@Component
public class ReportQuery {

	private static final String NAME = "(select d.name from salesmanager.product_description d where d.product_id = p.product_id "
			+ "order by d.language_id limit 1)";

	private final JdbcTemplate jdbc;

	public ReportQuery(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<Map<String, Object>> salesByDay(Integer businessId, Integer branchId, LocalDate from, LocalDate to) {
		return jdbc.queryForList("""
				with s as (
				  select invoice_date as day, count(*) as invoices, sum(taxable_total) as taxable, sum(tax_total) as tax,
				         sum(grand_total) as total
				  from lylac_erp.erp_sales_invoice
				  where business_id = ? and branch_id = ? and invoice_date between ? and ?
				  group by invoice_date),
				r as (
				  select r.return_date as day, count(*) as returns,
				         sum((select coalesce(sum(l.taxable_value), 0) from lylac_erp.erp_sales_return_line l where l.return_id = r.id)) as return_taxable,
				         sum(r.total) as return_total
				  from lylac_erp.erp_sales_return r
				  where r.business_id = ? and r.branch_id = ? and r.return_date between ? and ?
				  group by r.return_date)
				select coalesce(s.day, r.day) as day, coalesce(s.invoices, 0) as invoices, coalesce(s.taxable, 0) as taxable,
				       coalesce(s.tax, 0) as tax, coalesce(s.total, 0) as total, coalesce(r.returns, 0) as returns,
				       coalesce(r.return_taxable, 0) as return_taxable, coalesce(r.return_total, 0) as return_total,
				       coalesce(s.total, 0) - coalesce(r.return_total, 0) as net
				from s full outer join r on r.day = s.day
				order by 1
				""", businessId, branchId, from, to, businessId, branchId, from, to);
	}

	public List<Map<String, Object>> salesByProduct(Integer businessId, Integer branchId, LocalDate from, LocalDate to) {
		return jdbc.queryForList("""
				with s as (
				  select l.product_id, sum(l.quantity) as qty, sum(l.taxable_value) as taxable,
				         sum(l.cgst + l.sgst + l.igst + l.cess) as tax, sum(l.cost_value) as cost
				  from lylac_erp.erp_sales_invoice_line l join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id
				  where i.business_id = ? and i.branch_id = ? and i.invoice_date between ? and ?
				  group by l.product_id),
				r as (
				  select l.product_id, sum(l.quantity) as qty, sum(l.taxable_value) as taxable, sum(l.cost_value) as cost
				  from lylac_erp.erp_sales_return_line l join lylac_erp.erp_sales_return x on x.id = l.return_id
				  where x.business_id = ? and x.branch_id = ? and x.return_date between ? and ?
				  group by l.product_id)
				select p.product_id, p.sku, %s as name, coalesce(f.base_unit, 'UNIT') as unit,
				       coalesce(s.qty, 0) as sold, coalesce(r.qty, 0) as returned,
				       coalesce(s.taxable, 0) - coalesce(r.taxable, 0) as net_taxable, coalesce(s.tax, 0) as tax,
				       coalesce(s.cost, 0) - coalesce(r.cost, 0) as cost,
				       coalesce(s.taxable, 0) - coalesce(r.taxable, 0) - coalesce(s.cost, 0) + coalesce(r.cost, 0) as margin
				from (select product_id from s union select product_id from r) k
				join salesmanager.product p on p.product_id = k.product_id
				left join s on s.product_id = k.product_id left join r on r.product_id = k.product_id
				left join lylac_erp.erp_product_profile f on f.product_id = k.product_id and f.business_id = ?
				order by net_taxable desc, p.sku
				""".formatted(NAME), businessId, branchId, from, to, businessId, branchId, from, to, businessId);
	}

	public List<Map<String, Object>> purchasesBySupplier(Integer businessId, Integer branchId, LocalDate from, LocalDate to) {
		return jdbc.queryForList("""
				with b as (
				  select supplier_id, count(*) as bills, sum(taxable_total) as taxable, sum(tax_total) as tax,
				         sum(grand_total) as total
				  from lylac_erp.erp_purchase_invoice
				  where business_id = ? and branch_id = ? and status = 'RECEIVED' and invoice_date between ? and ?
				  group by supplier_id),
				r as (
				  select supplier_id, sum(total) as returned
				  from lylac_erp.erp_purchase_return
				  where business_id = ? and branch_id = ? and return_date between ? and ?
				  group by supplier_id)
				select s.id as supplier_id, s.name, s.gstin, coalesce(b.bills, 0) as bills, coalesce(b.taxable, 0) as taxable,
				       coalesce(b.tax, 0) as tax, coalesce(b.total, 0) as total, coalesce(r.returned, 0) as returned,
				       coalesce(b.total, 0) - coalesce(r.returned, 0) as net
				from lylac_erp.erp_supplier s
				left join b on b.supplier_id = s.id left join r on r.supplier_id = s.id
				where s.business_id = ? and (b.supplier_id is not null or r.supplier_id is not null)
				order by net desc, s.name
				""", businessId, branchId, from, to, businessId, branchId, from, to, businessId);
	}

	public List<Map<String, Object>> currentStock(Integer businessId, Integer branchId) {
		return jdbc.queryForList("""
				select p.product_id, p.sku, %s as name, coalesce(f.base_unit, 'UNIT') as unit,
				       sum(b.on_hand) as on_hand, sum(b.quarantined) as quarantined, sum(b.reserved) as reserved,
				       sum(b.on_hand - b.reserved) as available, count(*) filter (where b.on_hand + b.quarantined > 0) as batches,
				       min(t.expiry_date) filter (where b.on_hand > 0) as nearest_expiry,
				       sum(round((b.on_hand + b.quarantined) * t.purchase_cost, 2)) as value
				from lylac_erp.erp_inventory_balance b
				join lylac_erp.erp_inventory_batch t on t.id = b.batch_id
				join salesmanager.product p on p.product_id = b.product_id
				left join lylac_erp.erp_product_profile f on f.product_id = b.product_id and f.business_id = b.business_id
				where b.business_id = ? and b.branch_id = ?
				group by p.product_id, p.sku, f.base_unit
				having sum(b.on_hand + b.quarantined) > 0
				order by name, p.sku
				""".formatted(NAME), businessId, branchId);
	}

	public List<Map<String, Object>> lowStock(Integer businessId, Integer branchId) {
		return jdbc.queryForList("""
				select p.product_id, p.sku, %s as name, coalesce(f.base_unit, 'UNIT') as unit, f.reorder_level,
				       coalesce(sum(b.on_hand - b.reserved), 0) as available,
				       f.reorder_level - coalesce(sum(b.on_hand - b.reserved), 0) as shortfall
				from lylac_erp.erp_product_profile f
				join salesmanager.product p on p.product_id = f.product_id
				left join lylac_erp.erp_inventory_balance b on b.product_id = f.product_id and b.branch_id = ? and b.business_id = ?
				where f.business_id = ? and f.store_id = ? and f.reorder_level > 0
				group by p.product_id, p.sku, f.base_unit, f.reorder_level
				having coalesce(sum(b.on_hand - b.reserved), 0) <= f.reorder_level
				order by shortfall desc, p.sku
				""".formatted(NAME), branchId, businessId, businessId, branchId);
	}

	public List<Map<String, Object>> valuation(Integer businessId, Integer branchId) {
		return jdbc.queryForList("""
				select p.sku, %s as name, t.batch_no, t.expiry_date, t.status, coalesce(f.base_unit, 'UNIT') as unit,
				       b.on_hand + b.quarantined as held, t.purchase_cost as unit_cost,
				       round((b.on_hand + b.quarantined) * t.purchase_cost, 2) as value
				from lylac_erp.erp_inventory_balance b
				join lylac_erp.erp_inventory_batch t on t.id = b.batch_id
				join salesmanager.product p on p.product_id = b.product_id
				left join lylac_erp.erp_product_profile f on f.product_id = b.product_id and f.business_id = b.business_id
				where b.business_id = ? and b.branch_id = ? and b.on_hand + b.quarantined > 0
				order by name, t.expiry_date nulls last, t.batch_no
				""".formatted(NAME), businessId, branchId);
	}

	/** Stock held at cost for the whole business, for the dashboard. */
	public java.math.BigDecimal stockValue(Integer businessId, Integer branchId) {
		return jdbc.queryForObject("""
				select coalesce(sum(round((b.on_hand + b.quarantined) * t.purchase_cost, 2)), 0)
				from lylac_erp.erp_inventory_balance b join lylac_erp.erp_inventory_batch t on t.id = b.batch_id
				where b.business_id = ? and b.branch_id = ?
				""", java.math.BigDecimal.class, businessId, branchId);
	}

	public java.math.BigDecimal salesTotal(Integer businessId, Integer branchId, LocalDate from, LocalDate to) {
		return jdbc.queryForObject("""
				select (select coalesce(sum(grand_total), 0) from lylac_erp.erp_sales_invoice
				        where business_id = ? and branch_id = ? and invoice_date between ? and ?)
				     - (select coalesce(sum(total), 0) from lylac_erp.erp_sales_return
				        where business_id = ? and branch_id = ? and return_date between ? and ?)
				""", java.math.BigDecimal.class, businessId, branchId, from, to, businessId, branchId, from, to);
	}
}
