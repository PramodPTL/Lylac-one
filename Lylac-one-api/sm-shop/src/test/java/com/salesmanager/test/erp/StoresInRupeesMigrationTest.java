package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * V56 moves the stores that are in one of the two built-in foreign currencies, CAD and USD, to rupees, and
 * leaves every other store as it is.
 *
 * Each test migrates its own fresh PostgreSQL database to V55; nothing here runs against shared data.
 */
class StoresInRupeesMigrationTest {

	private ErpTestDatabase postgres;

	@BeforeEach
	void aDatabaseBeforeTheChange() {
		postgres = ErpTestDatabase.start();
		flyway("55").migrate();
	}

	@AfterEach
	void stop() {
		postgres.stop();
	}

	@Test
	void storesInCanadianAndUsDollarsMoveToRupees() throws SQLException {
		currencies("(1, 'CAD'), (2, 'USD'), (3, 'INR'), (4, 'EUR')");
		stores("(1, 'DEFAULT', 1), (2, 'RAMDEV', 1), (3, 'NOCURRENCY', 2), (4, 'INDIAN', 3), (5, 'CHOSEN', 4)");

		flyway("56").migrate();

		assertEquals("DEFAULT:INR,RAMDEV:INR,NOCURRENCY:INR,INDIAN:INR,CHOSEN:EUR",
				text("select string_agg(s.store_code || ':' || c.currency_currency_code, ',' order by s.merchant_id)"
						+ " from salesmanager.merchant_store s join salesmanager.currency c using (currency_id)"));
	}

	@Test
	void aDatabaseWithNoRupeesKeepsItsStores() throws SQLException {
		currencies("(1, 'CAD')");
		stores("(1, 'DEFAULT', 1)");

		flyway("56").migrate();

		assertEquals("1", text("select string_agg(currency_id::text, ',') from salesmanager.merchant_store"));
	}

	@Test
	void anEmptyDatabaseIsLeftForTheApplicationToFill() throws SQLException {
		flyway("56").migrate();

		assertEquals("0", text("select count(*) from salesmanager.merchant_store"));
	}

	private void currencies(String rows) throws SQLException {
		run("insert into salesmanager.currency (currency_id, currency_currency_code) values " + rows);
	}

	private void stores(String rows) throws SQLException {
		run("insert into salesmanager.merchant_store (merchant_id, store_code, store_name, store_email, currency_id,"
				+ " country_id, language_id, store_slug) select v.id, v.code, v.code, 'store@example.com', v.currency, 1, 1,"
				+ " lower(v.code) from (values " + rows + ") as v(id, code, currency)");
	}

	private Flyway flyway(String target) {
		return Flyway.configure()
				.dataSource(postgres.url(), postgres.username(), postgres.password())
				.locations("classpath:db/migration", "classpath:db/migration-postgresql")
				.schemas("salesmanager", "lylac_storefront", "lylac_erp")
				.defaultSchema("salesmanager")
				.target(target)
				.load();
	}

	private void run(String... statements) throws SQLException {
		try (Connection c = connect(); Statement s = c.createStatement()) {
			// the rows need no other reference data
			s.execute("set session_replication_role = replica");
			for (String sql : statements) {
				s.execute(sql);
			}
		}
	}

	private String text(String sql) throws SQLException {
		try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
			rs.next();
			return rs.getString(1);
		}
	}

	private Connection connect() throws SQLException {
		return DriverManager.getConnection(postgres.url(), postgres.username(), postgres.password());
	}
}
