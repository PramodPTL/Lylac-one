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
 * Customer frontend Phase 3b, migration V26 (ADR 0041): every existing account gets its delivery
 * address, else its billing address, as its one default saved address; an account with no usable
 * address gets none. The table then refuses a second default for the same customer and loses its
 * rows when the customer is deleted.
 *
 * A fresh PostgreSQL 16 is migrated to V25 with three accounts, then to the latest version; nothing
 * here runs against shared data.
 */
class CustomerAddressBookMigrationTest {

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
	void existingAddressesBecomeTheDefaultAndTheTableKeepsOneDefault() throws SQLException {
		flyway("25").migrate();
		try (Connection c = connect(); Statement s = c.createStatement()) {
			// the rows only need their addresses: the store and language foreign keys are not what this test is about
			s.execute("set session_replication_role = replica");
			s.execute("insert into salesmanager.country (country_id, country_isocode) values (9001, 'IN'), (9002, 'CA')");
			// delivery address filled: it is copied, with the delivery name and phone
			s.execute("insert into salesmanager.customer (customer_id, billing_first_name, billing_last_name, "
					+ "customer_email_address, billing_country_id, language_id, merchant_id, billing_street_address, "
					+ "billing_city, billing_postcode, delivery_first_name, delivery_last_name, delivery_telephone, "
					+ "delivery_street_address, delivery_city, delivery_postcode, delivery_state, delivery_country_id) "
					+ "values (501, 'Asha', 'Rao', 'asha@m.test', 9001, 1, 1, 'Old billing', 'Pune', '411001', "
					+ "'Asha', 'R', '9000000001', '12 MG Road', 'Pune', '411002', 'MH', 9001)");
			// only a billing address: it is copied
			s.execute("insert into salesmanager.customer (customer_id, billing_first_name, billing_last_name, "
					+ "customer_email_address, billing_country_id, language_id, merchant_id, billing_street_address, "
					+ "billing_city, billing_postcode, billing_telephone) "
					+ "values (502, 'Ravi', 'Kumar', 'ravi@m.test', 9002, 1, 1, '5 King St', 'Toronto', 'M5V 1A1', '4160000000')");
			// no street: nothing to copy
			s.execute("insert into salesmanager.customer (customer_id, billing_first_name, billing_last_name, "
					+ "customer_email_address, billing_country_id, language_id, merchant_id) "
					+ "values (503, 'Neha', 'Shah', 'neha@m.test', 9001, 1, 1)");
		}

		flyway("latest").migrate();

		try (Connection c = connect(); Statement s = c.createStatement()) {
			assertEquals(2, count(s, "select count(*) from lylac_storefront.customer_address"));
			try (ResultSet rs = s.executeQuery("select label, first_name, last_name, phone, address_line, city, "
					+ "state_province, country_code, postal_code, is_default from lylac_storefront.customer_address "
					+ "where customer_id = 501")) {
				rs.next();
				assertEquals("HOME", rs.getString("label"));
				assertEquals("Asha", rs.getString("first_name"));
				assertEquals("R", rs.getString("last_name"));
				assertEquals("9000000001", rs.getString("phone"));
				assertEquals("12 MG Road", rs.getString("address_line"));
				assertEquals("MH", rs.getString("state_province"));
				assertEquals("IN", rs.getString("country_code"));
				assertEquals("411002", rs.getString("postal_code"));
				assertEquals(true, rs.getBoolean("is_default"));
			}
			try (ResultSet rs = s.executeQuery("select address_line, country_code, phone from lylac_storefront.customer_address "
					+ "where customer_id = 502")) {
				rs.next();
				assertEquals("5 King St", rs.getString("address_line"));
				assertEquals("CA", rs.getString("country_code"));
				assertEquals("4160000000", rs.getString("phone"));
			}
			assertEquals(0, count(s, "select count(*) from lylac_storefront.customer_address where customer_id = 503"));

			SQLException secondDefault = assertThrows(SQLException.class, () -> s.execute(
					"insert into lylac_storefront.customer_address (customer_id, label, first_name, address_line, city, "
							+ "country_code, postal_code, is_default) values (501, 'WORK', 'Asha', '1 Office', 'Pune', 'IN', '411003', true)"));
			assertEquals("23505", secondDefault.getSQLState(), "one default per customer");
			SQLException badLabel = assertThrows(SQLException.class, () -> s.execute(
					"insert into lylac_storefront.customer_address (customer_id, label, first_name, address_line, city, "
							+ "country_code, postal_code) values (501, 'SHOP', 'Asha', '1 Office', 'Pune', 'IN', '411003')"));
			assertEquals("23514", badLabel.getSQLState(), "label check");

			s.execute("delete from salesmanager.customer where customer_id = 502");
			assertEquals(0, count(s, "select count(*) from lylac_storefront.customer_address where customer_id = 502"),
					"the address goes with its customer");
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
