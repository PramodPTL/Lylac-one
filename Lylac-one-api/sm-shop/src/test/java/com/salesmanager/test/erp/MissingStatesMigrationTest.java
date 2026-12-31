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
 * V55 adds Uttar Pradesh and India's eight union territories to a database that already has the state
 * list, once each and in every language, and leaves one that somebody already added alone.
 *
 * Each test migrates its own fresh PostgreSQL database to V54; nothing here runs against shared data.
 */
class MissingStatesMigrationTest {

	private static final String ADDED = "Andaman and Nicobar Islands,Chandigarh,"
			+ "Dadra and Nagar Haveli and Daman and Diu,Delhi,Jammu and Kashmir,Ladakh,Lakshadweep,Puducherry,Uttar Pradesh";

	private ErpTestDatabase postgres;

	@BeforeEach
	void aDatabaseBeforeTheChange() {
		postgres = ErpTestDatabase.start();
		flyway("54").migrate();
	}

	@AfterEach
	void stop() {
		postgres.stop();
	}

	@Test
	void everyMissingStateIsAddedOnceInEveryLanguage() throws SQLException {
		indiaWithGujarat();

		flyway("55").migrate();

		assertEquals(ADDED, namesIn(1));
		assertEquals(ADDED, namesIn(2));
		assertEquals("10", text("select count(*) from salesmanager.zone where country_id = 9"));
		assertEquals("0", text("select count(*) from salesmanager.zone where country_id <> 9"));
	}

	@Test
	void theApplicationNeverGetsAnIdTheMigrationUsed() throws SQLException {
		indiaWithGujarat();

		flyway("55").migrate();

		assertEquals("t", text("select nextval('salesmanager.zone_seq') > max(zone_id) from salesmanager.zone"));
		assertEquals("t", text("select nextval('salesmanager.zone_description_seq') > max(description_id)"
				+ " from salesmanager.zone_description"));
	}

	@Test
	void oneThatIsAlreadyThereStaysAsItIs() throws SQLException {
		indiaWithGujarat();
		run("insert into salesmanager.zone (zone_id, zone_code, country_id) values (-1, 'DL', 9), (-2, 'Ladakh', 9)",
				"insert into salesmanager.zone_description (description_id, name, language_id, zone_id) values"
						+ " (-1, 'delhi', 1, -1), (-2, 'Ladakh UT', 1, -2)");

		flyway("55").migrate();

		assertEquals("DL", text("select string_agg(z.zone_code, ',') from salesmanager.zone z"
				+ " join salesmanager.zone_description d on d.zone_id = z.zone_id where lower(d.name) = 'delhi'"));
		assertEquals("Ladakh UT", text("select string_agg(d.name, ',') from salesmanager.zone z"
				+ " join salesmanager.zone_description d on d.zone_id = z.zone_id where z.zone_code = 'Ladakh'"));
		assertEquals("10", text("select count(*) from salesmanager.zone"));
	}

	@Test
	void anEmptyDatabaseIsLeftForTheApplicationToFill() throws SQLException {
		flyway("55").migrate();

		assertEquals("0", text("select count(*) from salesmanager.zone"));
	}

	private void indiaWithGujarat() throws SQLException {
		run("insert into salesmanager.language (language_id, code) values (1, 'en'), (2, 'es')",
				"insert into salesmanager.country (country_id, country_isocode, country_supported) values (9, 'IN', true)",
				"insert into salesmanager.zone (zone_id, zone_code, country_id)"
						+ " values (nextval('salesmanager.zone_seq'), 'Gujarat', 9)",
				"insert into salesmanager.zone_description (description_id, name, language_id, zone_id)"
						+ " select nextval('salesmanager.zone_description_seq'), 'Gujarat', 1, zone_id from salesmanager.zone");
	}

	private String namesIn(int language) throws SQLException {
		return text("select string_agg(name, ',' order by name) from salesmanager.zone_description"
				+ " where name <> 'Gujarat' and language_id = " + language);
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
