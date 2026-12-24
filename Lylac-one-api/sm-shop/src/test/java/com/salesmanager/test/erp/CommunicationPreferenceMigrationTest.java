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
 * Customer frontend Phase 5b, migration V29: promotional e-mail choices allow one row per customer,
 * sender, channel and category (Lylac-One rows and pharmacy rows each), only known values, and go
 * with the customer or the store.
 */
class CommunicationPreferenceMigrationTest {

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
	void oneRowPerChoiceKnownValuesOnlyAndRowsGoWithCustomerAndStore() throws SQLException {
		Flyway.configure()
				.dataSource(POSTGRES.url(), POSTGRES.username(), POSTGRES.password())
				.locations("classpath:db/migration", "classpath:db/migration-postgresql")
				.schemas("salesmanager", "lylac_storefront", "lylac_erp")
				.defaultSchema("salesmanager")
				.load()
				.migrate();
		try (Connection c = DriverManager.getConnection(POSTGRES.url(), POSTGRES.username(), POSTGRES.password());
				Statement s = c.createStatement()) {
			s.execute("set session_replication_role = replica");
			s.execute("insert into salesmanager.merchant_store (merchant_id, store_code, store_name, store_email, country_id, currency_id, language_id) "
					+ "values (7301, 'PREFA', 'Pref A', 'a@pref.test', 1, 1, 1), (7302, 'PREFB', 'Pref B', 'b@pref.test', 1, 1, 1)");
			s.execute("insert into salesmanager.customer (customer_id, billing_first_name, billing_last_name, customer_email_address, "
					+ "billing_country_id, language_id, merchant_id) values (7401, 'A', 'B', 'c@pref.test', 1, 1, 7301), "
					+ "(7402, 'C', 'D', 'd@pref.test', 1, 1, 7301)");
			s.execute("set session_replication_role = origin");
			s.execute(row(7401, null, "EMAIL", "PROMOTIONS", true));
			s.execute(row(7401, 7301, "EMAIL", "PROMOTIONS", false));
			s.execute(row(7401, 7302, "EMAIL", "PROMOTIONS", true));
			s.execute(row(7402, null, "EMAIL", "PROMOTIONS", true));

			assertEquals("23505", assertThrows(SQLException.class, () -> s.execute(row(7401, null, "EMAIL", "PROMOTIONS", false))).getSQLState(),
					"one Lylac-One row per choice");
			assertEquals("23505", assertThrows(SQLException.class, () -> s.execute(row(7401, 7301, "EMAIL", "PROMOTIONS", true))).getSQLState(),
					"one pharmacy row per choice");
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute(row(7402, 7301, "SMS", "PROMOTIONS", true))).getSQLState());
			assertEquals("23514", assertThrows(SQLException.class, () -> s.execute(row(7402, 7301, "EMAIL", "ORDER_UPDATES", true))).getSQLState());
			assertEquals("23503", assertThrows(SQLException.class, () -> s.execute(row(7402, 9999, "EMAIL", "PROMOTIONS", true))).getSQLState());

			s.execute("delete from salesmanager.merchant_store where merchant_id = 7302");
			assertEquals(3, count(s), "the store's rows go with it");
			s.execute("delete from salesmanager.customer where customer_id = 7401");
			assertEquals(1, count(s), "the customer's rows go with them");
		}
	}

	private static String row(long customer, Integer store, String channel, String category, boolean optedIn) {
		return "insert into lylac_storefront.customer_communication_preference (customer_id, merchant_id, channel, category, "
				+ "opted_in, consent_text_version, source) values (" + customer + ", " + store + ", '" + channel + "', '"
				+ category + "', " + optedIn + ", 'v1', 'ACCOUNT_SETTINGS')";
	}

	private static long count(Statement s) throws SQLException {
		try (ResultSet rs = s.executeQuery("select count(*) from lylac_storefront.customer_communication_preference")) {
			rs.next();
			return rs.getLong(1);
		}
	}
}
