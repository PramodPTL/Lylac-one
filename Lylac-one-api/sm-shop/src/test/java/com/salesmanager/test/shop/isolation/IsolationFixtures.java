package com.salesmanager.test.shop.isolation;

import com.salesmanager.core.model.merchant.MerchantStore;

/** Two stores used by the isolation tests. Ids are above 127 on purpose, so a
 * boxed {@code Integer !=} comparison would be caught. */
final class IsolationFixtures {

	static final int STORE_A_ID = 1001;
	static final int STORE_B_ID = 2002;

	private IsolationFixtures() {
	}

	static MerchantStore store(int id, String code) {
		MerchantStore store = new MerchantStore();
		store.setId(Integer.valueOf(id));
		store.setCode(code);
		return store;
	}

	static MerchantStore storeA() {
		return store(STORE_A_ID, "PHARMA_A");
	}

	static MerchantStore storeB() {
		return store(STORE_B_ID, "PHARMA_B");
	}
}
