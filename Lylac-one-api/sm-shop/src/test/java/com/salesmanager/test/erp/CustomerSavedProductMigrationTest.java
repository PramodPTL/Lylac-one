package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * Customer frontend Phase 2a, migration V27 (ADR 0042): the saved-products table keeps one row per
 * customer, product and list, refuses an unknown list or a quantity out of range, and loses its
 * rows with the customer, the product or the store. A fresh PostgreSQL 16; no shared data.
 */
class CustomerSavedProductMigrationTest {

	private static ErpTestDatabase POSTGRES;

	@BeforeAll
	static void start() {
		POSTGRES = ErpTestDatabase.start();
	}

	@AfterAll
	static void stop() {
		POSTGRES.stop();
	}

	@Test
	void rowsAreUniqueCheckedAndGoWithTheirCustomerProductAndStore() throws SQLException {
		Flyway.configure()
				.dataSource(POSTGRES.url(), POSTGRES.username(), POSTGRES.password())
				.locations("classpath:db/migration", "classpath:db/migration-postgresql")
				.schemas("salesmanager", "lylac_storefront", "lylac_erp")
				.defaultSchema("salesmanager")
				.load()
				.migrate();
		try (Connection c = DriverManager.getConnection(POSTGRES.url(), POSTGRES.username(), POSTGRES.password());
				Statement s = c.createStatement()) {
			// parents with only the columns this test needs; their own foreign keys are not what it is about
			s.execute("set session_replication_role = replica");
			s.execute("insert into salesmanager.merchant_store (merchant_id, store_code, store_name, store_email, country_id, currency_id, language_id) "
					+ "values (7001, 'SAVEDA', 'Saved A', 'a@saved.test', 1, 1, 1), (7002, 'SAVEDB', 'Saved B', 'b@saved.test', 1, 1, 1)");
			s.execute("insert into salesmanager.product (product_id, sku, merchant_id) values (7101, 'S-1', 7001), (7102, 'S-2', 7002)");
			s.execute("insert into salesmanager.customer (customer_id, billing_first_name, billing_last_name, customer_email_address, "
					+ "billing_country_id, language_id, merchant_id) values (7201, 'A', 'B', 'c@saved.test', 1, 1, 7001)");
			s.execute("set session_replication_role = origin");
			s.execute(row(7101, 7001, "WISHLIST", 1));
			s.execute(row(7101, 7001, "SAVED_FOR_LATER", 3));
			s.execute(row(7102, 7002, "WISHLIST", 1));

			assertEquals("23505", assertThrows(SQLException.class, () -> s.execute(row(7101, 7001, "WISHLIST", 1))).getSQLState(),
					"one row per customer, product and list");
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute(row(7101, 7001, "CART", 1))).getSQLState());
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute(row(7102, 7002, "SAVED_FOR_LATER", 1000))).getSQLState());

			s.execute("delete from salesmanager.product where product_id = 7101");
			assertEquals(1, count(s), "the product's rows go with it");
			assertEquals("23503", assertThrows(SQLException.class, () -> s.execute(row(7101, 7001, "WISHLIST", 1))).getSQLState(),
					"a deleted product cannot be saved");
			// the store's own product row would block deleting the store, so the saved row names a
			// product kept elsewhere: only the store reference is under test here
			s.execute("insert into salesmanager.product (product_id, sku, merchant_id) values (7104, 'S-4', 7001)");
			s.execute(row(7104, 7002, "WISHLIST", 1));
			s.execute("delete from salesmanager.product where product_id = 7102");
			assertEquals(1, count(s));
			s.execute("delete from salesmanager.merchant_store where merchant_id = 7002");
			assertEquals(0, count(s), "the store's rows go with it");
			s.execute("insert into salesmanager.product (product_id, sku, merchant_id) values (7103, 'S-3', 7001)");
			s.execute(row(7103, 7001, "WISHLIST", 1));
			s.execute("delete from salesmanager.customer where customer_id = 7201");
			assertEquals(0, count(s), "the customer's rows go with them");
		}
	}

	private static String row(long product, int store, String list, int quantity) {
		return "insert into lylac_storefront.customer_saved_product (customer_id, product_id, merchant_id, list_type, quantity) "
				+ "values (7201, " + product + ", " + store + ", '" + list + "', " + quantity + ")";
	}

	private static long count(Statement s) throws SQLException {
		try (ResultSet rs = s.executeQuery("select count(*) from lylac_storefront.customer_saved_product")) {
			rs.next();
			return rs.getLong(1);
		}
	}
}
