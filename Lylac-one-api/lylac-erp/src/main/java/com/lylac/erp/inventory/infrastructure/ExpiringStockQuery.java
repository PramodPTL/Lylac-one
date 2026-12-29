package com.lylac.erp.inventory.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Batches of one branch that hold stock and have an expiry date, paged, filtered and sorted in SQL. Every
 * query takes the business and the branch, so it never reads another pharmacy's rows. It joins the product's
 * name (salesmanager) and, for the supplier filter, the purchase bills that brought the batch in.
 */
@Component
public class ExpiringStockQuery {

	public record Row(Long batchId, Long productId, String productName, String batchNo, LocalDate expiryDate,
			String status, int onHand, int reserved, int quarantined, BigDecimal unitCost, BigDecimal value) {
	}

	/** Days are both included; null leaves a filter out. {@code text} is found in the product's name, SKU or batch number. */
	public record Filter(String text, LocalDate from, LocalDate to, Long supplierId) {
	}

	public record Totals(int nearBatches, BigDecimal nearValue, int expiredBatches, BigDecimal expiredValue) {
	}

	private static final String NAME = "(select d.name from salesmanager.product_description d "
			+ "where d.product_id = t.product_id order by d.language_id limit 1)";
	private static final String UNITS = "(b.on_hand + b.quarantined)";
	private static final String VALUE = "round(coalesce(t.purchase_cost, 0) * " + UNITS + ", 2)";

	/** The orders the list may take; each is a fixed SQL fragment. */
	private static final Map<String, String> ORDERS = Map.of("expiry", "t.expiry_date", "product", "lower(" + NAME + ")",
			"quantity", UNITS, "value", VALUE);

	private static final String HELD = " from lylac_erp.erp_inventory_batch t "
			+ "join lylac_erp.erp_inventory_balance b on b.batch_id = t.id "
			+ "where t.business_id = :business and t.branch_id = :branch and b.business_id = :business "
			+ "and t.expiry_date is not null and t.status <> 'WRITTEN_OFF' and " + UNITS + " > 0 ";

	private final NamedParameterJdbcTemplate jdbc;

	public ExpiringStockQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public static List<String> sorts() {
		return List.of("expiry", "product", "quantity", "value");
	}

	public long count(Integer businessId, Integer branchId, Filter filter) {
		MapSqlParameterSource p = scope(businessId, branchId);
		return jdbc.queryForObject("select count(*)" + HELD + where(filter, p), p, Long.class);
	}

	/** One page; ties are broken by the batch id, so a row is on one page only. */
	public List<Row> page(Integer businessId, Integer branchId, Filter filter, String sort, boolean descending, int limit,
			long offset) {
		String order = ORDERS.get(sort);
		if (order == null) {
			throw new IllegalArgumentException("sort");
		}
		String direction = descending ? " desc" : " asc";
		MapSqlParameterSource p = scope(businessId, branchId).addValue("limit", limit).addValue("offset", offset);
		return jdbc.query("select t.id, t.product_id, " + NAME + " as product_name, t.batch_no, t.expiry_date, t.status, "
				+ "b.on_hand, b.reserved, b.quarantined, coalesce(t.purchase_cost, 0) as unit_cost, " + VALUE + " as value"
				+ HELD + where(filter, p) + "order by " + order + direction + ", t.id" + direction
				+ " limit :limit offset :offset", p,
				(rs, i) -> new Row(rs.getLong("id"), rs.getLong("product_id"), rs.getString("product_name"),
						rs.getString("batch_no"), rs.getObject("expiry_date", LocalDate.class), rs.getString("status"),
						rs.getInt("on_hand"), rs.getInt("reserved"), rs.getInt("quarantined"), rs.getBigDecimal("unit_cost"),
						rs.getBigDecimal("value")));
	}

	/** What has expired before {@code day}, and what expires from it to {@code until}, at cost. */
	public Totals totals(Integer businessId, Integer branchId, LocalDate day, LocalDate until) {
		MapSqlParameterSource p = scope(businessId, branchId).addValue("day", day).addValue("until", until);
		return jdbc.queryForObject("select count(*) filter (where t.expiry_date >= :day) as near_batches, "
				+ "coalesce(sum(" + VALUE + ") filter (where t.expiry_date >= :day), 0) as near_value, "
				+ "count(*) filter (where t.expiry_date < :day) as expired_batches, "
				+ "coalesce(sum(" + VALUE + ") filter (where t.expiry_date < :day), 0) as expired_value"
				+ HELD + "and t.expiry_date <= :until", p,
				(rs, i) -> new Totals(rs.getInt("near_batches"), rs.getBigDecimal("near_value"), rs.getInt("expired_batches"),
						rs.getBigDecimal("expired_value")));
	}

	private static MapSqlParameterSource scope(Integer businessId, Integer branchId) {
		return new MapSqlParameterSource("business", businessId).addValue("branch", branchId);
	}

	private static String where(Filter f, MapSqlParameterSource p) {
		List<String> and = new ArrayList<>();
		if (f.text() != null && !f.text().isBlank()) {
			p.addValue("text", f.text().trim().toLowerCase(java.util.Locale.ROOT));
			and.add("(position(:text in lower(t.batch_no)) > 0 or exists (select 1 from salesmanager.product p "
					+ "where p.product_id = t.product_id and position(:text in lower(p.sku)) > 0) "
					+ "or exists (select 1 from salesmanager.product_description d where d.product_id = t.product_id "
					+ "and position(:text in lower(d.name)) > 0))");
		}
		if (f.from() != null) {
			p.addValue("from", f.from());
			and.add("t.expiry_date >= :from");
		}
		if (f.to() != null) {
			p.addValue("to", f.to());
			and.add("t.expiry_date <= :to");
		}
		if (f.supplierId() != null) {
			p.addValue("supplier", f.supplierId());
			and.add("exists (select 1 from lylac_erp.erp_purchase_invoice_line l "
					+ "join lylac_erp.erp_purchase_invoice i on i.id = l.invoice_id "
					+ "where l.batch_id = t.id and i.business_id = :business and i.supplier_id = :supplier)");
		}
		return and.isEmpty() ? "" : "and " + String.join(" and ", and) + " ";
	}
}
