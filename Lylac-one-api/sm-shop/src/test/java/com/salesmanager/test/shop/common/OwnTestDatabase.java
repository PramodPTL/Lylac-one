package com.salesmanager.test.shop.common;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;

/**
 * Gives a test class that starts its own Spring context (one with its own properties) its own
 * in-memory database. Each context builds its schema from the entities with "create", which drops
 * and recreates the tables and id sequences. On the shared database that reset the sequences under
 * the other context, whose next ids then collided with rows already saved (seen in CI as duplicate
 * keys on ORDER_PRODUCT and ORDER_PRODUCT_PRICE, depending on the order the classes ran in).
 *
 * <p>The database address is read by the legacy placeholder configurer, which looks at system
 * properties and not at test properties, so the address is set as a system property while this
 * context starts and removed once it has started.
 */
public abstract class OwnTestDatabase implements ApplicationContextInitializer<ConfigurableApplicationContext> {

	private static final String PROPERTY = "lylac.test.db.url";
	private static final String INIT = ";AUTOCOMMIT=OFF;NON_KEYWORDS=VALUE;INIT=CREATE SCHEMA IF NOT EXISTS SALESMANAGER\\;"
			+ "CREATE SCHEMA IF NOT EXISTS LYLAC_STOREFRONT\\;CREATE SCHEMA IF NOT EXISTS LYLAC_ERP\\;"
			+ "CREATE DOMAIN IF NOT EXISTS JSONB AS VARCHAR";

	private final String name;

	protected OwnTestDatabase(String name) {
		this.name = name;
	}

	@Override
	public void initialize(ConfigurableApplicationContext context) {
		String previous = System.getProperty(PROPERTY);
		if (previous != null) {
			// another suite (PostgreSQL) chose the database; leave it as it is
			return;
		}
		System.setProperty(PROPERTY, "jdbc:h2:mem:SALESMANAGER-TEST-" + name + INIT);
		context.addApplicationListener(event -> {
			if (event instanceof ContextRefreshedEvent) {
				System.clearProperty(PROPERTY);
			}
		});
	}

	/** For the order status e-mail test's context. */
	public static class OrderEmail extends OwnTestDatabase {
		public OrderEmail() {
			super("ORDER-EMAIL");
		}
	}

	/** For the CORS allow-list test's context. */
	public static class Cors extends OwnTestDatabase {
		public Cors() {
			super("CORS");
		}
	}
}
