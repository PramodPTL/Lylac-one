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
 * Customer frontend Phase 2b, migration V28 (ADR 0042): when a customer already has two open carts
 * at one store, every one but the most recently changed loses its owner (no cart is deleted), and
 * then a unique index allows one open cart per customer and store; ordered carts do not count.
 */
class OpenCartPerCustomerMigrationTest {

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
	void duplicatesAreReleasedNotDeletedAndTheIndexHoldsAfterwards() throws SQLException {
		flyway("27").migrate();
		try (Connection c = connect(); Statement s = c.createStatement()) {
			s.execute("set session_replication_role = replica");
			s.execute(cart(1, 501, 7, null, "2026-12-01"));
			s.execute(cart(2, 501, 7, null, "2026-12-20"));
			s.execute(cart(3, 501, 7, 0L, "2026-12-10"));
			s.execute(cart(4, 501, 7, 900L, "2026-12-21"));
			s.execute(cart(5, 501, 8, null, "2026-12-02"));
		}
		flyway("latest").migrate();
		try (Connection c = connect(); Statement s = c.createStatement()) {
			assertEquals(5, count(s, "select count(*) from salesmanager.shopping_cart"), "no cart deleted");
			assertEquals(501, owner(s, 2), "the newest open cart keeps its owner");
			assertEquals(0, owner(s, 1), "older open carts are released");
			assertEquals(0, owner(s, 3));
			assertEquals(501, owner(s, 4), "an ordered cart is left alone");
			assertEquals(501, owner(s, 5), "another store's cart is left alone");
			s.execute("set session_replication_role = replica");
			assertEquals("23505", assertThrows(SQLException.class,
					() -> s.execute("update salesmanager.shopping_cart set customer_id = 501 where shp_cart_id = 1")).getSQLState());
			s.execute("update salesmanager.shopping_cart set order_id = 901 where shp_cart_id = 2");
			s.execute("update salesmanager.shopping_cart set customer_id = 501 where shp_cart_id = 1");
			assertEquals(501, owner(s, 1), "once the open cart is ordered, a new one may be owned");
		}
	}

	private static String cart(long id, long customer, int store, Long orderId, String modified) {
		return "insert into salesmanager.shopping_cart (shp_cart_id, shp_cart_code, customer_id, merchant_id, order_id, date_modified) "
				+ "values (" + id + ", 'c" + id + "', " + customer + ", " + store + ", " + orderId + ", '" + modified + "')";
	}

	private static long owner(Statement s, long id) throws SQLException {
		try (ResultSet rs = s.executeQuery("select coalesce(customer_id, 0) from salesmanager.shopping_cart where shp_cart_id = " + id)) {
			rs.next();
			return rs.getLong(1);
		}
	}

	private static Connection connect() throws SQLException {
		return DriverManager.getConnection(POSTGRES.url(), POSTGRES.username(), POSTGRES.password());
	}

	private static long count(Statement s, String sql) throws SQLException {
		try (ResultSet rs = s.executeQuery(sql)) {
			rs.next();
			return rs.getLong(1);
		}
	}
}
