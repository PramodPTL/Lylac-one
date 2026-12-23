package com.salesmanager.test.erp;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * An empty PostgreSQL database for one test class group. Normally a PostgreSQL 16 container
 * (decision D16). On a machine without Docker, set ERP_TEST_DB_URL to the {@code postgres} database
 * of a local server used for tests only (and ERP_TEST_DB_USER, ERP_TEST_DB_PASSWORD): a new
 * database is created there for each run and left behind.
 */
final class ErpTestDatabase {

	private final String url;
	private final String username;
	private final String password;
	private final PostgreSQLContainer container;

	private ErpTestDatabase(String url, String username, String password, PostgreSQLContainer container) {
		this.url = url;
		this.username = username;
		this.password = password;
		this.container = container;
	}

	static ErpTestDatabase start() {
		String server = System.getenv("ERP_TEST_DB_URL");
		if (server == null || server.isBlank()) {
			PostgreSQLContainer container = new PostgreSQLContainer("postgres:16-alpine");
			container.start();
			return new ErpTestDatabase(container.getJdbcUrl(), container.getUsername(), container.getPassword(),
					container);
		}
		String user = System.getenv().getOrDefault("ERP_TEST_DB_USER", "postgres");
		String password = System.getenv().getOrDefault("ERP_TEST_DB_PASSWORD", "");
		String name = "erp_test_" + UUID.randomUUID().toString().replace("-", "");
		try (Connection connection = DriverManager.getConnection(server, user, password);
				Statement statement = connection.createStatement()) {
			statement.execute("create database " + name);
		} catch (SQLException e) {
			throw new IllegalStateException("Could not create a test database on " + server, e);
		}
		int query = server.indexOf('?');
		String base = query < 0 ? server : server.substring(0, query);
		String parameters = query < 0 ? "" : server.substring(query);
		return new ErpTestDatabase(base.substring(0, base.lastIndexOf('/') + 1) + name + parameters, user, password,
				null);
	}

	String url() {
		return url;
	}

	String username() {
		return username;
	}

	String password() {
		return password;
	}

	void stop() {
		if (container != null) {
			container.stop();
		}
	}
}
