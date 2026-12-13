package com.salesmanager.shop.store.facade.storefront;

import jakarta.inject.Inject;

import org.springframework.stereotype.Service;

import com.salesmanager.core.business.services.storefront.StoreFrontService;
import com.salesmanager.core.model.storefront.StoreFrontResponse;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;

@Service
public class StorefrontFacadeImpl implements StorefrontFacade {

    private final StoreFrontService storeFrontService;

    @Inject
    public StorefrontFacadeImpl(StoreFrontService storeFrontService) {
        this.storeFrontService = storeFrontService;
    }

    @Override
    public StoreFrontResponse getStoreFrontByStoreCode(String storeCode) {
        StoreFrontResponse response = storeFrontService.getStoreFrontByStoreCode(storeCode);
        if (response == null) {
            throw new ResourceNotFoundException("Storefront for store [" + storeCode + "] not found");
        }
        return response;
    }
}
