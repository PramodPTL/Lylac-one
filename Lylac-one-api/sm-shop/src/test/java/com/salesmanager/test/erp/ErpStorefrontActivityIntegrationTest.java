package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.services.storefront.analytics.StorefrontActivityService;
import com.salesmanager.core.business.services.storefront.analytics.StorefrontActivityService.EventInput;

/**
 * Storefront plan R6 on PostgreSQL (V35, ADR 0048): the same counter adds up across requests
 * through the insert-or-add statement, and the table refuses unknown events and negative counts.
 */
class ErpStorefrontActivityIntegrationTest extends ErpPostgresTestSupport {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private StorefrontActivityService activity;

	@BeforeEach
	void on() {
		System.setProperty("lylac.storefront.features.analytics", "true");
	}

	@AfterEach
	void off() {
		System.clearProperty("lylac.storefront.features.analytics");
	}

	@Test
	void theSameCounterAddsUp() {
		Integer store = jdbc.queryForObject("select merchant_id from salesmanager.merchant_store where store_code = 'DEFAULT'", Integer.class);
		long before = total(store);
		activity.record(store, List.of(new EventInput("CHECKOUT_STARTED", null), new EventInput("CHECKOUT_STARTED", null)));
		activity.record(store, List.of(new EventInput("CHECKOUT_STARTED", null)));
		assertEquals(before + 3, total(store));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_storefront.storefront_daily_count where merchant_id = ?"
				+ " and event = 'CHECKOUT_STARTED' and \"day\" = (now() at time zone 'Asia/Kolkata')::date", Integer.class, store));
	}

	private long total(Integer store) {
		Long value = jdbc.queryForObject("select coalesce(sum(count), 0) from lylac_storefront.storefront_daily_count"
				+ " where merchant_id = ? and event = 'CHECKOUT_STARTED'", Long.class, store);
		return value == null ? 0 : value;
	}

	@Test
	void theTableRefusesUnknownEventsAndNegativeCounts() {
		String insert = "insert into lylac_storefront.storefront_daily_count (merchant_id, \"day\", event, target_type, target_id, count)"
				+ " values (1, current_date - 400, ?, '', '', ?)";
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "ORDER_PLACED", 1));
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, "SEARCH", -1));
	}
}
