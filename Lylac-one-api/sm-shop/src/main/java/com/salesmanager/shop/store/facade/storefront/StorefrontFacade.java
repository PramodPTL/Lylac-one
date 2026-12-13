package com.salesmanager.shop.store.facade.storefront;

import com.salesmanager.core.model.storefront.StoreFrontResponse;

public interface StorefrontFacade {

    StoreFrontResponse getStoreFrontByStoreCode(String storeCode);
}
