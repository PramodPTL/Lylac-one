package com.salesmanager.shop.store.api.storefront;

import javax.inject.Inject;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.model.storefront.StoreFrontResponse;
import com.salesmanager.shop.store.facade.storefront.StorefrontFacade;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.SwaggerDefinition;
import io.swagger.annotations.Tag;

@RestController
@RequestMapping("/api")
@Api(tags = { "StoreFront and store management resource (StoreFront - Store Management Api)" })
@SwaggerDefinition(tags = {
        @Tag(name = "StoreFront and store management", description = "Edit StoreFront (retailers) and stores") })
public class StoreFrontApi {

    private final StorefrontFacade storefrontFacade;

    @Inject
    public StoreFrontApi(StorefrontFacade storefrontFacade) {
        this.storefrontFacade = storefrontFacade;
    }

    @GetMapping(value = "/store/{storeCode}", produces = MediaType.APPLICATION_JSON_VALUE)
    @ApiOperation(httpMethod = "GET", value = "Get storefront data for a store", response = StoreFrontResponse.class)
    public StoreFrontResponse getStoreFront(@PathVariable String storeCode) {
        return storefrontFacade.getStoreFrontByStoreCode(storeCode);
    }
}
