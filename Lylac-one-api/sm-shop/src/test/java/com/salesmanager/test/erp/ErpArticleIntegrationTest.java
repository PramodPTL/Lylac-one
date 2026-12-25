package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Storefront plan R5 on PostgreSQL (V33, V34; ADR 0047): the article table refuses a published
 * article with no reviewer, a bad address and a second library article at one address; the draft
 * articles arrive as drafts with no reviewer, so none is public.
 */
class ErpArticleIntegrationTest extends ErpPostgresTestSupport {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void theDraftArticlesArriveAsDraftsWithNoReviewer() {
		assertEquals(6, jdbc.queryForObject("select count(*) from lylac_storefront.article where merchant_id is null "
				+ "and status = 'DRAFT' and reviewer_id is null and reviewed_at is null and published_at is null "
				+ "and slug in ('how-to-read-a-medicine-label', 'storing-medicines-at-home', 'oral-rehydration-solution-basics', "
				+ "'disposing-of-old-medicines', 'fever-in-adults-when-to-get-help', 'questions-to-ask-your-pharmacist')", Integer.class));
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_storefront.article where status = 'PUBLISHED' "
				+ "and reviewer_id is null", Integer.class));
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_storefront.medical_reviewer where name like 'Dr %' "
				+ "and created_at < now() - interval '1 day'", Integer.class), "no reviewer comes with the release");
	}

	@Test
	void theDatabaseRefusesArticlesThatBreakTheRules() {
		String insert = "insert into lylac_storefront.article (slug, title, summary, category, blocks, author_name, status, "
				+ "published_at, created_at, updated_at) values (?, 'T', 'S', 'C', '[]'::jsonb, 'A', ?, ?, now(), now())";
		String slug = "pg-rule-" + Long.toHexString(System.nanoTime());
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(insert, slug, "PUBLISHED", java.sql.Timestamp.from(java.time.Instant.now())),
				"a published article needs a reviewer and a review date");
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "Not A Slug", "DRAFT", null),
				"lower-case letters, digits and single hyphens");
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, slug + "-x", "GONE", null),
				"known statuses only");
		jdbc.update(insert, slug, "DRAFT", null);
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, slug, "DRAFT", null),
				"one library article per address");
		// a pharmacy's own article may share a library address
		jdbc.update("insert into lylac_storefront.article (merchant_id, slug, title, summary, category, blocks, author_name, "
				+ "status, created_at, updated_at) values (1, ?, 'T', 'S', 'C', '[]'::jsonb, 'A', 'DRAFT', now(), now())", slug);
	}
}
