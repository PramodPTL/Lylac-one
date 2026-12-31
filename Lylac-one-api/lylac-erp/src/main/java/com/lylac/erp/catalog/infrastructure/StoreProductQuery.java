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
			String composition, int onlineFactor, String onlineUnit, BigDecimal contentQuantity, String contentUnit) {
	}

	/** A counter search result: the product, its ERP details, and whether the SKU or a pack's barcode is the text. */
	public record SaleRow(StoreProductRow product, Long globalProductId, String genericName, String brand,
			String baseUnit, Boolean looseSaleAllowed, Integer reorderLevel, boolean skuMatch, String barcodeUnit) {
	}

	private static final String COLUMNS = "select p.product_id, p.merchant_id, p.sku, "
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
			+ "coalesce(g.composition, pp.composition) as composition, "
			// base units in one online unit (ADR 0051): the strip, else the smallest pack that is sold
			+ "coalesce((select ou.factor from lylac_erp.erp_product_unit ou where ou.product_id = p.product_id "
			+ "  and ou.sellable and ou.factor > 1 "
			+ "  order by case when ou.unit_code = 'STRIP' then 0 else 1 end, ou.factor limit 1), 1) as online_factor, "
			+ "coalesce((select ou.unit_code from lylac_erp.erp_product_unit ou where ou.product_id = p.product_id "
			+ "  and ou.sellable and ou.factor > 1 "
			+ "  order by case when ou.unit_code = 'STRIP' then 0 else 1 end, ou.factor limit 1), "
			+ "  coalesce(epp.base_unit, 'UNIT')) as online_unit, epp.content_quantity, epp.content_unit ";

	private static final String FROM = "from salesmanager.product p "
			+ "left join lylac_storefront.pharmacy_product pp on pp.product_id = p.product_id "
			+ "left join lylac_erp.erp_product_profile epp on epp.product_id = p.product_id "
			+ "left join lylac_erp.erp_global_product g on g.id = epp.global_product_id ";

	private static final String SELECT = COLUMNS + FROM;

	/**
	 * What the shop sells a product as (units plan, phase 5): its online unit and the base units in it, the base unit
	 * and the content of one. Only products with ERP details have a row.
	 */
	public record SoldAsRow(Long productId, String sku, String unit, int factor, String baseUnit,
			BigDecimal contentQuantity, String contentUnit) {
	}

	private static final String SOLD_AS = "select p.product_id, p.sku, "
			+ "coalesce((select ou.unit_code from lylac_erp.erp_product_unit ou where ou.product_id = p.product_id "
			+ "  and ou.sellable and ou.factor > 1 "
			+ "  order by case when ou.unit_code = 'STRIP' then 0 else 1 end, ou.factor limit 1), epp.base_unit) as unit, "
			+ "coalesce((select ou.factor from lylac_erp.erp_product_unit ou where ou.product_id = p.product_id "
			+ "  and ou.sellable and ou.factor > 1 "
			+ "  order by case when ou.unit_code = 'STRIP' then 0 else 1 end, ou.factor limit 1), 1) as factor, "
			+ "epp.base_unit, epp.content_quantity, epp.content_unit "
			+ "from salesmanager.product p join lylac_erp.erp_product_profile epp on epp.product_id = p.product_id "
			+ "and epp.store_id = p.merchant_id ";

	private static SoldAsRow soldAsRow(ResultSet rs, int n) throws SQLException {
		return new SoldAsRow(rs.getLong("product_id"), rs.getString("sku"), rs.getString("unit"), rs.getInt("factor"),
				rs.getString("base_unit"), rs.getBigDecimal("content_quantity"), rs.getString("content_unit"));
	}

	/** What the shop sells these products as; each product's own store and ERP details. */
	public List<SoldAsRow> soldAs(Collection<Long> productIds) {
		if (productIds == null || productIds.isEmpty()) {
			return List.of();
		}
		return jdbc.query(SOLD_AS + "where p.product_id in (:ids)", new MapSqlParameterSource("ids", productIds),
				StoreProductQuery::soldAsRow);
	}

	/** The same for the SKUs of one store, as an order's lines name their products. */
	public List<SoldAsRow> soldAsBySku(Integer storeId, Collection<String> skus) {
		if (storeId == null || skus == null || skus.isEmpty()) {
			return List.of();
		}
		return jdbc.query(SOLD_AS + "where p.merchant_id = :store and p.sku in (:skus)",
				new MapSqlParameterSource("store", storeId).addValue("skus", skus), StoreProductQuery::soldAsRow);
	}

	/** The brand: the shared master's, else the store's own (not the placeholder every new store starts with). */
	private static final String BRAND = "coalesce(g.brand, (select md.name from salesmanager.manufacturer mf "
			+ "join salesmanager.manufacturer_description md on md.manufacturer_id = mf.manufacturer_id "
			+ "where mf.manufacturer_id = p.manufacturer_id and mf.code <> 'DEFAULT' order by md.language_id limit 1))";

	private final NamedParameterJdbcTemplate jdbc;

	public StoreProductQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Where a product list matches its search text (SKU or any of its names). */
	private static final String MATCHES = "where p.merchant_id in (:stores) and (:exact = '' or lower(p.sku) like :q or "
			+ "exists (select 1 from salesmanager.product_description d where d.product_id = p.product_id "
			+ "and lower(d.name) like :q)) ";

	/** The orders a product page may take (ADR 0050); each is a fixed SQL fragment. */
	public enum ProductOrder {
		ID("p.product_id"),
		SKU("lower(p.sku)"),
		NAME("(select lower(d.name) from salesmanager.product_description d where d.product_id = p.product_id "
				+ "order by d.language_id limit 1)");

		private final String sql;

		ProductOrder(String sql) {
			this.sql = sql;
		}
	}

	private static MapSqlParameterSource matching(Collection<Integer> storeIds, String text) {
		String q = text == null ? "" : text.trim().toLowerCase();
		return new MapSqlParameterSource().addValue("stores", storeIds).addValue("q", "%" + q + "%").addValue("exact", q);
	}

	/** How many products of {@code storeIds} match {@code text}. */
	public long count(Collection<Integer> storeIds, String text) {
		Long n = jdbc.queryForObject("select count(*) " + FROM + MATCHES, matching(storeIds, text), Long.class);
		return n == null ? 0 : n;
	}

	/** One page of the products of {@code storeIds} that match {@code text}, in {@code order}. */
	public List<StoreProductRow> page(Collection<Integer> storeIds, String text, ProductOrder order, boolean descending,
			long offset, int limit) {
		String direction = descending ? " desc" : " asc";
		MapSqlParameterSource p = matching(storeIds, text).addValue("limit", limit).addValue("offset", offset);
		return jdbc.query(SELECT + MATCHES + "order by " + order.sql + direction + " nulls last, p.product_id" + direction
				+ " limit :limit offset :offset", p, StoreProductQuery::row);
	}

	public List<StoreProductRow> search(Collection<Integer> storeIds, String text, int limit) {
		String q = text == null ? "" : text.trim().toLowerCase();
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("stores", storeIds)
				.addValue("q", "%" + q + "%").addValue("exact", q).addValue("limit", limit);
		return jdbc.query(SELECT + "where p.merchant_id in (:stores) and (:exact = '' or lower(p.sku) like :q or "
				+ "exists (select 1 from salesmanager.product_description d where d.product_id = p.product_id "
				+ "and lower(d.name) like :q)) order by p.product_id limit :limit", p, StoreProductQuery::row);
	}

	/**
	 * Products of one branch for the counter, best match first: exact SKU or barcode, name starting with the
	 * text, name or SKU containing it, then generic name, brand or composition. What is in stock comes first
	 * within each group, by the v1 quantity (the projection of sellable stock, ADR 0029).
	 */
	public List<SaleRow> searchForSale(Integer businessId, Integer storeId, String text, int limit) {
		String raw = text == null ? "" : text.trim();
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("business", businessId).addValue("store", storeId)
				.addValue("raw", raw).addValue("q", raw.toLowerCase()).addValue("limit", limit);
		String name = "exists (select 1 from salesmanager.product_description d where d.product_id = p.product_id and ";
		String unit = "from lylac_erp.erp_product_unit u where u.product_id = p.product_id "
				+ "and u.business_id = :business and u.barcode = :raw";
		String ranked = "select p.product_id, case when lower(p.sku) = :q or g.gtin = :raw or exists (select 1 " + unit
				+ ") then 0 when " + name + "starts_with(lower(d.name), :q)) then 1 "
				+ "when strpos(lower(p.sku), :q) > 0 or " + name + "strpos(lower(d.name), :q) > 0) then 2 "
				+ "when strpos(lower(concat_ws(chr(10), g.generic_name, " + BRAND
				+ ", coalesce(g.composition, pp.composition))), :q) > 0 then 3 end as rank, "
				+ "exists (select 1 from salesmanager.product_availability a where a.product_id = p.product_id "
				+ "and a.quantity > 0) as in_stock " + FROM + "where p.merchant_id = :store";
		return jdbc.query(COLUMNS + ", g.id as global_id, g.generic_name, " + BRAND + " as brand, epp.base_unit, "
				+ "epp.loose_sale_allowed, epp.reorder_level, lower(p.sku) = :q as sku_match, "
				+ "(select u.unit_code " + unit + " and u.sellable limit 1) as barcode_unit " + FROM
				+ "join (" + ranked + ") m on m.product_id = p.product_id where p.merchant_id = :store "
				+ "and m.rank is not null order by m.rank, m.in_stock desc, name, p.product_id limit :limit", p,
				(rs, n) -> new SaleRow(row(rs, n), (Long) rs.getObject("global_id"), rs.getString("generic_name"),
						rs.getString("brand"), rs.getString("base_unit"), (Boolean) rs.getObject("loose_sale_allowed"),
						(Integer) rs.getObject("reorder_level"), rs.getBoolean("sku_match"), rs.getString("barcode_unit")));
	}

	/** The strength and maker of a product where they are known: from the shared master, else the store's brand. */
	public record LabelRow(Long productId, String strength, String manufacturer) {
	}

	public List<LabelRow> labels(Integer storeId, Collection<Long> productIds) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("store", storeId).addValue("ids", productIds);
		return jdbc.query("select p.product_id, nullif(g.strength, '') as strength, coalesce(nullif(g.manufacturer, ''), "
				+ BRAND + ") as maker " + FROM + "where p.merchant_id = :store and p.product_id in (:ids)", p,
				(rs, n) -> new LabelRow(rs.getLong("product_id"), rs.getString("strength"), rs.getString("maker")));
	}

	/** Spaces and punctuation do not tell two names apart: "Dolo-650" is "DOLO 650". */
	private static final String NAME_NOISE = "[\\s.,()/+-]+";
	/** Shorter names would be the start of too many others. */
	private static final int MIN_PREFIX = 4;

	/**
	 * Products of one branch with the same name but for case, spaces and punctuation, those where one name
	 * begins the other ("Dolo 650" and "Dolo 650 Tablet"), and the one whose pack has {@code barcode}.
	 */
	public List<StoreProductRow> similar(Integer businessId, Integer storeId, String name, String barcode, int limit) {
		String plain = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT).replaceAll(NAME_NOISE, "");
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("business", businessId).addValue("store", storeId)
				.addValue("name", plain).addValue("barcode", barcode == null ? "" : barcode).addValue("noise", NAME_NOISE)
				.addValue("min", MIN_PREFIX).addValue("limit", limit);
		String other = "regexp_replace(lower(d.name), :noise, '', 'g')";
		String same = "exists (select 1 from salesmanager.product_description d where d.product_id = p.product_id and :name <> '' "
				+ "and " + other + " = :name)";
		String begins = "exists (select 1 from salesmanager.product_description d where d.product_id = p.product_id "
				+ "and least(length(:name), length(" + other + ")) >= :min "
				+ "and (starts_with(" + other + ", :name) or starts_with(:name, " + other + ")))";
		String barcoded = "exists (select 1 from lylac_erp.erp_product_unit u where u.product_id = p.product_id "
				+ "and u.business_id = :business and u.barcode = :barcode)";
		return jdbc.query(SELECT + "where p.merchant_id = :store and (" + barcoded + " or " + same + " or " + begins + ") "
				+ "order by case when " + barcoded + " then 0 when " + same + " then 1 else 2 end, p.product_id limit :limit",
				p, StoreProductQuery::row);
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
				(Boolean) rs.getObject("prescription_required"), rs.getString("composition"),
				rs.getInt("online_factor"), rs.getString("online_unit"), rs.getBigDecimal("content_quantity"),
				rs.getString("content_unit"));
	}
}
