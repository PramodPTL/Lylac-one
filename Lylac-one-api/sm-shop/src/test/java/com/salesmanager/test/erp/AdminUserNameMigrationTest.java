package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Audit SEC-02, the migration: V22 reports admin user names that are already used more than once
 * (ignoring case) and stops without changing a row; once they are fixed by hand it adds a unique
 * index on lower(admin_name), so the database itself refuses a second account with the same name.
 *
 * A fresh PostgreSQL 16 is migrated to V21 with two accounts whose names differ only in case, as an
 * existing database could hold them; nothing in this test runs against shared data.
 */
class AdminUserNameMigrationTest {

	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

	@BeforeAll
	static void start() {
		POSTGRES.start();
	}

	@AfterAll
	static void stop() {
		POSTGRES.stop();
	}

	private static Flyway flyway(String target) {
		return Flyway.configure()
				.dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
				.locations("classpath:db/migration", "classpath:db/migration-postgresql")
				.schemas("salesmanager", "lylac_storefront", "lylac_erp")
				.defaultSchema("salesmanager")
				.target(target)
				.load();
	}

	@Test
	void duplicatesAreReportedAndNothingChangesThenTheIndexRefusesASecondName() throws SQLException {
		flyway("21").migrate();
		try (Connection c = connect(); Statement s = c.createStatement()) {
			// the rows only need a name: foreign keys are not what this test is about
			s.execute("set session_replication_role = replica");
			s.execute("insert into salesmanager.users (user_id, admin_name, merchant_id) values (101, 'owner@a.test', 1)");
			s.execute("insert into salesmanager.users (user_id, admin_name, merchant_id) values (102, 'OWNER@a.test', 2)");
			s.execute("insert into salesmanager.users (user_id, admin_name, merchant_id) values (103, 'other@b.test', 2)");
		}

		FlywayException failure = assertThrows(FlywayException.class, () -> flyway("latest").migrate());
		assertTrue(failure.getMessage().contains("owner@a.test (user ids 101, 102)"), failure.getMessage());

		try (Connection c = connect(); Statement s = c.createStatement()) {
			assertEquals(3, count(s, "select count(*) from salesmanager.users"), "no user renamed or removed");
			assertEquals(1, count(s, "select count(*) from salesmanager.users where admin_name = 'OWNER@a.test'"));
			assertEquals(0, count(s, "select count(*) from pg_indexes where indexname = 'users_admin_name_lower_uk'"));
			assertEquals(0, count(s, "select count(*) from salesmanager.flyway_schema_history where version = '22' and success"));
			// the owner's fix, made by hand; Flyway needs the failed attempt cleared before it retries
			s.execute("delete from salesmanager.users where user_id = 102");
		}
		flyway("latest").repair();
		flyway("latest").migrate();

		try (Connection c = connect(); Statement s = c.createStatement()) {
			assertEquals(1, count(s, "select count(*) from pg_indexes where indexname = 'users_admin_name_lower_uk'"));
			s.execute("set session_replication_role = replica");
			SQLException refused = assertThrows(SQLException.class, () -> s.execute(
					"insert into salesmanager.users (user_id, admin_name, merchant_id) values (104, 'Owner@A.test', 3)"));
			assertEquals("23505", refused.getSQLState(), "unique violation");
		}
	}

	private static Connection connect() throws SQLException {
		return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
	}

	private static long count(Statement s, String sql) throws SQLException {
		try (ResultSet rs = s.executeQuery(sql)) {
			rs.next();
			return rs.getLong(1);
		}
	}
}
