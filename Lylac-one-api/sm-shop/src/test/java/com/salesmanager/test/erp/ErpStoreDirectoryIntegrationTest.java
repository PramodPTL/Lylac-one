package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.storefront.directory.StoreDirectoryService;
import com.salesmanager.core.business.services.storefront.directory.StoreDirectoryService.ProductOrder;
import com.salesmanager.core.model.merchant.MerchantStore;

/** Brand site plan, modules 6.1, 6.2 and 6.6 on PostgreSQL (V42, V43): the queries run and the keys hold. */
class ErpStoreDirectoryIntegrationTest extends ErpPostgresTestSupport {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private StoreDirectoryService directory;

	@Autowired
	private MerchantStoreService stores;

	@Test
	void aStoreIsListedOnlyWhileItAgrees() throws Exception {
		MerchantStore store = stores.getByCode(MerchantStore.DEFAULT_STORE);
		assertTrue(directory.listing(store).isEmpty(), "unlisted from the start");
		directory.setListed(store, true, "owner");
		assertEquals("owner", directory.listing(store).orElseThrow().getListedBy());
		assertFalse(directory.stores("", "", 0, 10).getTotalElements() > 1);
		directory.cities();
		assertEquals(0, directory.products("no such product", ProductOrder.NAME, 0, 10).getTotalElements());
		assertEquals(0, directory.products("no such product", ProductOrder.NEWEST, 0, 10).getTotalElements());
		directory.setListed(store, false, "owner");
		assertTrue(directory.listing(store).isEmpty());
	}

	@Test
	void aFavouriteNeedsARealCustomerAndStore() {
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
				"insert into lylac_storefront.customer_favourite_store (customer_id, merchant_id) values (-1, -1)"));
	}
}
