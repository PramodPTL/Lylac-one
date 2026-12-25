package com.salesmanager.test.shop.common;

import java.util.List;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * Gives every Spring test context its own in-memory H2 database. Each context builds its schema
 * from the entities with "create", which drops and recreates the tables and id sequences. On one
 * shared database, a context started later reset the sequences under the contexts already running,
 * whose next ids then collided with rows already saved (seen in CI as duplicate keys on
 * ORDER_PRODUCT and ORDER_PRODUCT_PRICE, depending on the order the classes ran in). Several test
 * classes start their own context (own properties, mock beans or support classes).
 *
 * <p>The database address is read by the legacy placeholder configurer, which looks at system
 * properties and not at test properties, so it is set as a system property while a context starts
 * and removed once it has started. A PostgreSQL address set by {@code ErpPostgresTestSupport} is
 * left as it is. Registered in {@code META-INF/spring.factories}; no test changes.
 */
public class OwnTestDatabase implements ContextCustomizerFactory {

	static final String PROPERTY = "lylac.test.db.url";
	private static final String INIT = ";AUTOCOMMIT=OFF;NON_KEYWORDS=VALUE;INIT=CREATE SCHEMA IF NOT EXISTS SALESMANAGER\\;"
			+ "CREATE SCHEMA IF NOT EXISTS LYLAC_STOREFRONT\\;CREATE SCHEMA IF NOT EXISTS LYLAC_ERP\\;"
			+ "CREATE DOMAIN IF NOT EXISTS JSONB AS VARCHAR";

	@Override
	public ContextCustomizer createContextCustomizer(Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
		return new Customizer();
	}

	/** One per context configuration; equal to every other, so it never splits the context cache. */
	static final class Customizer implements ContextCustomizer {

		@Override
		public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration config) {
			String current = System.getProperty(PROPERTY);
			if (current != null && !current.startsWith("jdbc:h2:")) {
				return;
			}
			System.setProperty(PROPERTY, "jdbc:h2:mem:SALESMANAGER-TEST-" + Integer.toHexString(System.identityHashCode(context)) + INIT);
			context.addApplicationListener(event -> {
				if (event instanceof ContextRefreshedEvent) {
					System.clearProperty(PROPERTY);
				}
			});
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Customizer;
		}

		@Override
		public int hashCode() {
			return Customizer.class.hashCode();
		}
	}
}
