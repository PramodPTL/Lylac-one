package com.salesmanager.shop.store.api.storefront;

import jakarta.inject.Inject;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.model.storefront.StoreFrontResponse;
import com.salesmanager.shop.store.facade.storefront.StorefrontFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api")
@Tag(name = "StoreFront and store management resource (StoreFront - Store Management Api)")
public class StoreFrontApi {

    private final StorefrontFacade storefrontFacade;

    @Inject
    public StoreFrontApi(StorefrontFacade storefrontFacade) {
        this.storefrontFacade = storefrontFacade;
    }

    @GetMapping(value = "/store/{storeCode}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get storefront data for a store")
    public StoreFrontResponse getStoreFront(@PathVariable String storeCode) {
        return storefrontFacade.getStoreFrontByStoreCode(storeCode);
    }
}
