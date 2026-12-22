package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;

import com.salesmanager.shop.model.catalog.product.ProductDescription;
import com.salesmanager.shop.model.catalog.product.PersistableProductPrice;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProductInventory;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Audit PERF-01: with ids from the SM_SEQUENCER table generator, each insert needed a second
 * ("isolated") connection while the request held one, so as many parallel writes as the pool had
 * connections waited for each other until the pool timed out, and failed with 500.
 *
 * Here the application runs with a pool of 4 connections, and 40 product creations run 10 at a time.
 * Each request now needs one connection, so the extra requests only queue for a moment and every one
 * succeeds.
 *
 * The pool size is read from database.properties, whose placeholder falls back to the system property
 * set below (the other PostgreSQL tests use 40). The marker property gives this class an application
 * context of its own; the property is put back after the class, before any other context starts.
 */
@TestPropertySource(properties = "lylac.test.small-pool=true")
class ParallelWritesPoolTest extends ErpPostgresTestSupport {

	private static final int POOL = 4;
	private static final int PARALLEL = 10;
	private static final int PRODUCTS = 40;
	private static final String POOL_PROPERTY = "lylac.test.db.maxPoolSize";
	private static String sharedPool;

	@BeforeAll
	static void smallPool() {
		sharedPool = System.getProperty(POOL_PROPERTY);
		System.setProperty(POOL_PROPERTY, String.valueOf(POOL));
	}

	@AfterAll
	static void sharedPoolAgain() {
		System.setProperty(POOL_PROPERTY, sharedPool);
	}

	@Autowired
	private HikariDataSource dataSource;

	@Test
	void parallelProductCreationsSucceedWithMoreWritersThanConnections() throws Exception {
		assertEquals(POOL, dataSource.getMaximumPoolSize(), "the test needs fewer connections than writers");
		Pharmacy pharmacy = signupPharmacy("PAR");

		ExecutorService pool = Executors.newFixedThreadPool(PARALLEL);
		List<Future<Integer>> results = new ArrayList<>();
		long started = System.nanoTime();
		try {
			for (int i = 0; i < PRODUCTS; i++) {
				String sku = pharmacy.code().toLowerCase() + "-" + i;
				Callable<Integer> create = () -> exchange(HttpMethod.POST,
						"/api/v2/private/product?store=" + pharmacy.code(), pharmacy.owner(), product(sku),
						String.class).getStatusCode().value();
				results.add(pool.submit(create));
			}
			List<Integer> failed = new ArrayList<>();
			for (Future<Integer> result : results) {
				int status = result.get(5, TimeUnit.MINUTES);
				if (status >= 300) {
					failed.add(status);
				}
			}
			long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started);
			assertEquals(List.of(), failed, PRODUCTS + " creations, " + failed.size() + " failed, in " + seconds + " s");
			assertTrue(seconds < 60, "took " + seconds + " s");
		} finally {
			pool.shutdownNow();
		}
	}

	private static PersistableProduct product(String sku) {
		PersistableProduct product = new PersistableProduct();
		product.setSku(sku);
		product.setPrice(BigDecimal.TEN);
		PersistableProductInventory inventory = new PersistableProductInventory();
		inventory.setQuantity(5);
		inventory.setSku(sku);
		PersistableProductPrice price = new PersistableProductPrice();
		price.setDefaultPrice(true);
		price.setPrice(BigDecimal.TEN);
		inventory.setPrice(price);
		product.setInventory(inventory);
		ProductDescription description = new ProductDescription();
		description.setName(sku);
		description.setLanguage("en");
		product.getDescriptions().add(description);
		return product;
	}

}
