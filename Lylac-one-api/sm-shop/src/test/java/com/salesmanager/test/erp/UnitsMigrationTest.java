package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Units plan phase 2, migration V50 (ADR 0055), on a fresh PostgreSQL 16 with the full schema: rows written
 * before it get the base unit they had on the day, read from the audit log, and keep every quantity, price and
 * tax. A line whose unit cannot be established, such as one bought in strips and received after its product was
 * renamed to tablets, stays empty. Content has its own check.
 */
class UnitsMigrationTest {

	private static ErpTestDatabase POSTGRES;

	@BeforeAll
	static void start() {
		POSTGRES = ErpTestDatabase.start();
	}

	@AfterAll
	static void stop() {
		POSTGRES.stop();
	}

	private static Flyway flyway(String target) {
		return Flyway.configure()
				.dataSource(POSTGRES.url(), POSTGRES.username(), POSTGRES.password())
				.locations("classpath:db/migration", "classpath:db/migration-postgresql")
				.schemas("salesmanager", "lylac_storefront", "lylac_erp")
				.defaultSchema("salesmanager")
				.target(target)
				.load();
	}

	@Test
	void oldLinesKeepTheUnitTheyHadOnTheDayAndEveryAmount() throws SQLException {
		flyway("39").migrate();
		try (Connection c = DriverManager.getConnection(POSTGRES.url(), POSTGRES.username(), POSTGRES.password());
				Statement s = c.createStatement()) {
			s.execute("set session_replication_role = replica");
			s.execute("insert into salesmanager.product (product_id, sku, merchant_id) values "
					+ "(9101, 'RENAMED', 9001), (9102, 'NEVER-SET', 9001), (9103, 'TABLET-ALL-ALONG', 9001), "
					+ "(9104, 'NO-LOG', 9001)");
			// 9101 was set to STRIP on day 1, then renamed to TABLET on day 3; 9103 was TABLET from day 0
			s.execute(audit(9101, "STRIP", "2026-12-01"));
			s.execute(audit(9101, "TABLET", "2026-12-03"));
			s.execute(audit(9103, "TABLET", "2026-11-30"));
			s.execute(profile(9101, "TABLET"));
			s.execute(profile(9103, "TABLET"));
			// a base unit the log does not explain is never guessed
			s.execute(profile(9104, "BOTTLE"));

			// a counter bill on day 2
			s.execute("insert into lylac_erp.erp_sales_invoice (id, business_id, created_at, branch_id, number, channel, "
					+ "pos_session_id, customer_account_id, invoice_date, taxable_total, tax_total, discount_total, round_off, "
					+ "grand_total, credit_amount) values (9201, 9001, '2026-12-02', 9001, 'S/1', 'POS', 1, 1, '2026-12-02', "
					+ "0, 0, 0, 0, 0, 0)");
			int line = 0;
			for (long product : new long[] { 9101, 9102, 9103, 9104 }) {
				s.execute("insert into lylac_erp.erp_sales_invoice_line (id, invoice_id, business_id, line_no, product_id, "
						+ "batch_id, quantity, mrp, unit_price, discount_percent, taxable_value, gst_rate, cgst, sgst, igst, cess, "
						+ "tax_category, cost_value, returned_quantity) values (" + (9300 + line) + ", 9201, 9001, " + (++line)
						+ ", " + product + ", 1, 24, 10.0000, 9.5000, 0, 203.57, 12, 12.21, 12.21, 0, 0, 'TAXABLE', 168, 0)");
			}

			// purchases: typed on day 2 and received on day 4, across the rename; received on day 2; two drafts
			purchase(s, 9401, "'2026-12-02'", "'2026-12-04'", 9101, 9501);
			purchase(s, 9402, "'2026-12-02'", "'2026-12-02'", 9103, 9502);
			purchase(s, 9403, "'2026-12-02'", "null", 9101, 9503);
			purchase(s, 9404, "'2026-12-02'", "null", 9103, 9504);
			s.execute("set session_replication_role = origin");
			String amountsBefore = amounts(s);

			flyway("latest").migrate();

			assertEquals("STRIP", unit(s, "erp_sales_invoice_line", 9300), "sold in strips before the rename");
			assertEquals("UNIT", unit(s, "erp_sales_invoice_line", 9301), "never set: the default");
			assertEquals("TABLET", unit(s, "erp_sales_invoice_line", 9302));
			assertNull(unit(s, "erp_sales_invoice_line", 9303), "the log does not explain BOTTLE");
			assertNull(unit(s, "erp_purchase_invoice_line", 9501), "typed in strips, received in tablets");
			assertEquals("TABLET", unit(s, "erp_purchase_invoice_line", 9502));
			assertNull(unit(s, "erp_purchase_invoice_line", 9503), "a draft typed in strips, open after the rename");
			assertEquals("TABLET", unit(s, "erp_purchase_invoice_line", 9504));
			assertEquals(amountsBefore, amounts(s), "no quantity, price or tax changes");
			try (ResultSet rs = s.executeQuery("select count(*) from lylac_erp.erp_sales_invoice_line where sold_unit is not "
					+ "null or sold_factor is not null")) {
				rs.next();
				assertEquals(0, rs.getInt(1), "old lines have no sold unit: they show their quantity in the base unit");
			}
			assertEquals(0, count(s, "select count(*) from pg_proc where proname = 'tmp_unit_at'"), "the helper is gone");

			// content of one base unit: a quantity above 0 with a known unit, or nothing
			s.execute("update lylac_erp.erp_product_profile set content_quantity = 10, content_unit = 'ML' where product_id = 9104");
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute("update lylac_erp.erp_product_profile "
					+ "set content_quantity = 10, content_unit = 'OZ' where product_id = 9104")).getSQLState());
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute("update lylac_erp.erp_product_profile "
					+ "set content_quantity = 0, content_unit = 'G' where product_id = 9104")).getSQLState());
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute("update lylac_erp.erp_product_profile "
					+ "set content_quantity = 5, content_unit = null where product_id = 9104")).getSQLState());
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute("update lylac_erp.erp_sales_invoice_line "
					+ "set sold_factor = 0 where id = 9300")).getSQLState());
		}
	}

	private static String audit(long product, String unit, String day) {
		return "insert into lylac_erp.erp_audit_event (business_id, entity_type, entity_id, action, after_json, occurred_at) "
				+ "values (9001, 'ProductProfile', '" + product + "', 'UPDATE', '{\"baseUnit\":\"" + unit
				+ "\",\"looseSale\":false,\"reorderLevel\":0}', '" + day + "')";
	}

	private static String profile(long product, String unit) {
		return "insert into lylac_erp.erp_product_profile (business_id, created_at, product_id, store_id, base_unit, "
				+ "loose_sale_allowed, reorder_level) values (9001, now(), " + product + ", 9001, '" + unit + "', false, 0)";
	}

	private static void purchase(Statement s, long id, String created, String received, long product, long lineId)
			throws SQLException {
		s.execute("insert into lylac_erp.erp_purchase_invoice (id, business_id, created_at, branch_id, supplier_id, "
				+ "supplier_invoice_no, invoice_date, status, taxable_total, tax_total, round_off, grand_total, version, "
				+ "received_at, number, journal_entry_id) values (" + id + ", 9001, " + created + ", 9001, 1, 'B-" + id
				+ "', '2026-12-02', '" + ("null".equals(received) ? "DRAFT" : "RECEIVED") + "', 0, 0, 0, 0, 0, " + received
				+ ", " + ("null".equals(received) ? "null, null" : "'PI/" + id + "', 1") + ")");
		s.execute("insert into lylac_erp.erp_purchase_invoice_line (id, invoice_id, business_id, line_no, product_id, "
				+ "batch_no, expiry_date, mrp, selling_price, quantity, free_quantity, rate, discount_percent, taxable_value, "
				+ "gst_rate, cgst, sgst, igst, cess, tax_category, unit_cost, returned_quantity) values (" + lineId + ", "
				+ id + ", 9001, 1, " + product + ", 'B1', '2028-01-01', 10.0000, 10.0000, 120, 0, 7.0000, 0, 840, 12, "
				+ "50.40, 50.40, 0, 0, 'TAXABLE', 7.0000, 0)");
	}

	private static String unit(Statement s, String table, long id) throws SQLException {
		try (ResultSet rs = s.executeQuery("select base_unit from lylac_erp." + table + " where id = " + id)) {
			rs.next();
			return rs.getString(1);
		}
	}

	/** Every quantity, price and tax of the lines, as text. */
	private static String amounts(Statement s) throws SQLException {
		StringBuilder out = new StringBuilder();
		try (ResultSet rs = s.executeQuery("select id, quantity, mrp, unit_price, taxable_value, cgst, sgst, igst, cost_value "
				+ "from lylac_erp.erp_sales_invoice_line order by id")) {
			while (rs.next()) {
				for (int i = 1; i <= 9; i++) {
					out.append(rs.getString(i)).append(',');
				}
			}
		}
		try (ResultSet rs = s.executeQuery("select id, quantity, free_quantity, mrp, selling_price, rate, taxable_value, cgst, "
				+ "sgst, unit_cost from lylac_erp.erp_purchase_invoice_line order by id")) {
			while (rs.next()) {
				for (int i = 1; i <= 10; i++) {
					out.append(rs.getString(i)).append(',');
				}
			}
		}
		return out.toString();
	}

	private static int count(Statement s, String sql) throws SQLException {
		try (ResultSet rs = s.executeQuery(sql)) {
			rs.next();
			return rs.getInt(1);
		}
	}
}
