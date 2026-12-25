package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Storefront plan R4 on PostgreSQL (V32, ADR 0046): the review tables refuse rows that break the
 * rules, and a product can now have more than one review, one per customer. The entities are checked
 * against these tables by the suite's schema validation.
 */
class ErpStoreReviewIntegrationTest extends ErpPostgresTestSupport {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void theDatabaseRefusesReviewsThatBreakTheRules() {
		Pharmacy p = activatedPharmacy("RVW");
		String review = "insert into lylac_storefront.store_review (merchant_id, order_id, rating, status, created_at) "
				+ "values (?, ?, ?, ?, now())";
		long order = System.nanoTime();
		jdbc.update(review, p.businessId(), order, 5, "PUBLISHED");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(review, p.businessId(), order, 4, "PUBLISHED"), "one review per order");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(review, p.businessId(), order + 1, 0, "PUBLISHED"), "at least one star");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(review, p.businessId(), order + 2, 6, "PUBLISHED"), "at most five stars");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(review, p.businessId(), order + 3, 3, "DELETED"), "known statuses only");
		Long reviewId = jdbc.queryForObject("select id from lylac_storefront.store_review where order_id = ?", Long.class, order);

		String report = "insert into lylac_storefront.review_report (store_review_id, product_review_id, reporter_customer_id, "
				+ "reporter_user_id, reason, created_at) values (?, ?, ?, ?, 'x', now())";
		jdbc.update(report, reviewId, null, null, 7L);
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(report, reviewId, null, null, 7L), "one report per person and review");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(report, null, null, null, 8L), "a report names a review");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(report, reviewId, null, null, null), "a report names who reported it");
		jdbc.update(report, reviewId, null, null, 8L);

		// deleting the review takes its reports with it
		jdbc.update("delete from lylac_storefront.store_review where id = ?", reviewId);
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_storefront.review_report where store_review_id = ?",
				Integer.class, reviewId));
	}

	@Test
	void aProductHasOneReviewPerCustomerNotOneInAll() {
		Pharmacy p = activatedPharmacy("RVP");
		Long product = newProduct(p, unique("RVP-"), 5, "30049099", 12.0);
		long first = 9_000_000L + (System.nanoTime() % 1_000_000L);
		String insert = "insert into salesmanager.product_review (product_review_id, reviews_rating, status, product_id) "
				+ "values (?, ?, 1, ?)";
		jdbc.update(insert, first, 4.0, product);
		jdbc.update(insert, first + 1, 2.0, product);
		assertEquals(2, jdbc.queryForObject("select count(*) from salesmanager.product_review where product_id = ?",
				Integer.class, product));

		String detail = "insert into lylac_storefront.product_review_detail (review_id, order_id, merchant_id, status, created_at) "
				+ "values (?, ?, ?, ?, now())";
		jdbc.update(detail, first, 1L, p.businessId(), "PUBLISHED");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(detail, first, 2L, p.businessId(), "PUBLISHED"), "one detail row per review");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(detail, first + 1, 2L, p.businessId(), "GONE"), "known statuses only");
		// deleting the product review takes its detail row with it
		jdbc.update("delete from salesmanager.product_review where product_review_id = ?", first);
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_storefront.product_review_detail where review_id = ?",
				Integer.class, first));
	}
}
