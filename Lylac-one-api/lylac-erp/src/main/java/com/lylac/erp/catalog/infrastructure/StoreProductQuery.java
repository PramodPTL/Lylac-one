package com.lylac.erp.catalog.infrastructure;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Read-only view of Shopizer products for the ERP: id, SKU, name, default price, v1 stock and the
 * pharmacy details (lylac_storefront.pharmacy_product). Every query is limited to the given stores,
 * which the caller takes from the ERP context.
 */
@Component
public class StoreProductQuery {

	public record StoreProductRow(Long productId, Integer storeId, String sku, String name, BigDecimal price,
			Integer v1Quantity, String hsnCode, BigDecimal gstRate, String drugSchedule, Boolean prescriptionRequired,
			String composition) {
	}

	private static final String SELECT = "select p.product_id, p.merchant_id, p.sku, "
			+ "(select d.name from salesmanager.product_description d where d.product_id = p.product_id "
			+ "  order by d.language_id limit 1) as name, "
			+ "(select pr.product_price_amount from salesmanager.product_price pr "
			+ "  join salesmanager.product_availability a on pr.product_avail_id = a.product_avail_id "
			+ "  where a.product_id = p.product_id order by pr.default_price desc nulls last, pr.product_price_id limit 1) as price, "
			+ "(select a.quantity from salesmanager.product_availability a where a.product_id = p.product_id "
			+ "  order by a.product_avail_id limit 1) as v1_quantity, "
			// a product linked to the shared master takes its HSN, schedule, prescription flag and
			// composition from the master (D6: the schedule is never overridden by the store)
			+ "coalesce(g.hsn_code, pp.hsn_code) as hsn_code, pp.gst_rate, "
			+ "case when g.id is not null then g.drug_schedule else pp.drug_schedule end as drug_schedule, "
			+ "case when g.id is not null then g.prescription_required else pp.prescription_required end as prescription_required, "
			+ "coalesce(g.composition, pp.composition) as composition "
			+ "from salesmanager.product p "
			+ "left join lylac_storefront.pharmacy_product pp on pp.product_id = p.product_id "
			+ "left join lylac_erp.erp_product_profile epp on epp.product_id = p.product_id "
			+ "left join lylac_erp.erp_global_product g on g.id = epp.global_product_id ";

	private final NamedParameterJdbcTemplate jdbc;

	public StoreProductQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<StoreProductRow> search(Collection<Integer> storeIds, String text, int limit) {
		String q = text == null ? "" : text.trim().toLowerCase();
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("stores", storeIds)
				.addValue("q", "%" + q + "%").addValue("exact", q).addValue("limit", limit);
		return jdbc.query(SELECT + "where p.merchant_id in (:stores) and (:exact = '' or lower(p.sku) like :q or "
				+ "exists (select 1 from salesmanager.product_description d where d.product_id = p.product_id "
				+ "and lower(d.name) like :q)) order by p.product_id limit :limit", p, StoreProductQuery::row);
	}

	public Optional<StoreProductRow> get(Collection<Integer> storeIds, Long productId) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("stores", storeIds).addValue("id", productId);
		return jdbc.query(SELECT + "where p.merchant_id in (:stores) and p.product_id = :id", p, StoreProductQuery::row)
				.stream().findFirst();
	}

	public Optional<StoreProductRow> bySku(Integer storeId, String sku) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("store", storeId).addValue("sku", sku);
		return jdbc.query(SELECT + "where p.merchant_id = :store and p.sku = :sku", p, StoreProductQuery::row).stream()
				.findFirst();
	}

	public List<StoreProductRow> withV1Stock(Integer storeId) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("store", storeId);
		return jdbc.query(SELECT + "where p.merchant_id = :store order by p.product_id", p, StoreProductQuery::row);
	}

	/**
	 * Writes the v1 stock quantity of a product, which is a read-only projection once the business
	 * uses ERP inventory (ADR 0029): the storefront and cart keep reading it unchanged.
	 */
	public int writeV1Quantity(Integer storeId, Long productId, int available) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("store", storeId).addValue("id", productId)
				.addValue("q", available);
		return jdbc.update("update salesmanager.product_availability set quantity = :q where product_id = :id "
				+ "and (merchant_id = :store or merchant_id is null)", p);
	}

	private static StoreProductRow row(ResultSet rs, int n) throws SQLException {
		return new StoreProductRow(rs.getLong("product_id"), rs.getInt("merchant_id"), rs.getString("sku"),
				rs.getString("name"), rs.getBigDecimal("price"), (Integer) rs.getObject("v1_quantity"),
				rs.getString("hsn_code"), rs.getBigDecimal("gst_rate"), rs.getString("drug_schedule"),
				(Boolean) rs.getObject("prescription_required"), rs.getString("composition"));
	}
}
