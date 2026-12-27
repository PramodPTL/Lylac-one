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
 * V37 removes French and the French names of countries and states from an existing database, and
 * leaves everything alone when a store, person or shop text still uses French.
 *
 * Each test migrates its own fresh PostgreSQL database to V36; nothing here runs against shared data.
 */
class RemoveFrenchMigrationTest {

	private ErpTestDatabase postgres;

	@BeforeEach
	void languagesAsShopizerFilledThem() throws SQLException {
		postgres = ErpTestDatabase.start();
		flyway("36").migrate();
		run("insert into salesmanager.language (language_id, code) values (1, 'en'), (2, 'fr'), (3, 'es')",
				"insert into salesmanager.country_description (description_id, name, language_id, country_id) values"
						+ " (1, 'India', 1, 9), (2, 'Inde', 2, 9), (3, 'India', 3, 9)",
				"insert into salesmanager.zone_description (description_id, name, language_id, zone_id) values"
						+ " (1, 'Gujarat', 1, 9), (2, 'Gujerat', 2, 9)");
	}

	@AfterEach
	void stop() {
		postgres.stop();
	}

	@Test
	void frenchAndItsReferenceNamesGoAndTheOtherLanguagesStay() throws SQLException {
		flyway("latest").migrate();

		assertEquals("en,es", text("select string_agg(code, ',' order by code) from salesmanager.language"));
		assertEquals("1,3", text("select string_agg(description_id::text, ',' order by description_id)"
				+ " from salesmanager.country_description"));
		assertEquals("Gujarat", text("select string_agg(name, ',') from salesmanager.zone_description"));
	}

	@Test
	void nothingChangesWhileAShopTextIsInFrench() throws SQLException {
		run("insert into salesmanager.product_description (description_id, name, language_id, product_id)"
				+ " values (1, 'Dolo', 2, 5)");

		flyway("latest").migrate();

		assertEquals("en,es,fr", text("select string_agg(code, ',' order by code) from salesmanager.language"));
		assertEquals("3", text("select count(*) from salesmanager.country_description"));
		assertEquals("1", text("select count(*) from salesmanager.product_description"));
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
			// the rows need no real country, state or product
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
