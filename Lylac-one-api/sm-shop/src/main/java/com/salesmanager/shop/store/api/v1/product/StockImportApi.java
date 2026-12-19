package com.salesmanager.shop.store.api.v1.product;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.catalog.stock.PersistableStockImport;
import com.salesmanager.shop.model.catalog.stock.PersistableStockSettings;
import com.salesmanager.shop.model.catalog.stock.ReadableStockImportResult;
import com.salesmanager.shop.model.catalog.stock.ReadableStockKey;
import com.salesmanager.shop.model.catalog.stock.ReadableStockSettings;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.stock.StockImportFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Stock import by SKU (ADR 0022).
 *
 * <ul>
 * <li>The store's admins import counts as JSON or CSV, set the low-stock level and make or remove
 * the store's stock key, under {@code /api/v1/private/store/{code}/stock}.</li>
 * <li>The store's own software sends counts to {@code PUT /api/v1/stock/{code}} with the stock key
 * in the {@code X-Stock-Key} header. The key works for that store's stock and nothing else.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Stock import by SKU (ADR 0022)")
public class StockImportApi {

    /** The header the store's own software sends its stock key in. */
    public static final String KEY_HEADER = "X-Stock-Key";

    private static final List<String> IMPORT_GROUPS = Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
            Constants.GROUP_ADMIN_CATALOGUE, Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList());
    private static final List<String> KEY_GROUPS = Stream.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
            Constants.GROUP_ADMIN_RETAILER).collect(Collectors.toList());

    private final StockImportFacade stockImportFacade;
    private final MerchantStoreService merchantStoreService;
    private final AuthorizationUtils authorizationUtils;

    public StockImportApi(StockImportFacade stockImportFacade, MerchantStoreService merchantStoreService,
            AuthorizationUtils authorizationUtils) {
        this.stockImportFacade = stockImportFacade;
        this.merchantStoreService = merchantStoreService;
        this.authorizationUtils = authorizationUtils;
    }

    @PutMapping(value = "/private/store/{code}/stock", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Import stock counts by SKU (JSON)")
    public ReadableStockImportResult importJson(@PathVariable String code, @RequestBody PersistableStockImport request) {
        MerchantStore store = adminStore(code, IMPORT_GROUPS);
        return stockImportFacade.importJson(store, request);
    }

    @PostMapping(value = "/private/store/{code}/stock/csv",
            consumes = { "text/csv", MediaType.TEXT_PLAIN_VALUE }, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Import stock counts by SKU (CSV with sku and quantity columns)")
    public ReadableStockImportResult importCsv(@PathVariable String code,
            @RequestParam(value = "countedAt", required = false) String countedAt, @RequestBody String csv) {
        MerchantStore store = adminStore(code, IMPORT_GROUPS);
        return stockImportFacade.importCsv(store, countedAt, csv);
    }

    @GetMapping(value = "/private/store/{code}/stock/settings", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "The store's low-stock level and whether it has a stock key")
    public ReadableStockSettings settings(@PathVariable String code) {
        MerchantStore store = adminStore(code, IMPORT_GROUPS);
        return stockImportFacade.settings(store);
    }

    @PutMapping(value = "/private/store/{code}/stock/settings", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Set the quantity below which the storefront says low stock")
    public ReadableStockSettings saveSettings(@PathVariable String code,
            @RequestBody PersistableStockSettings settings) {
        MerchantStore store = adminStore(code, IMPORT_GROUPS);
        return stockImportFacade.setLowStockThreshold(store, settings == null ? null : settings.getLowStockThreshold());
    }

    @PostMapping(value = "/private/store/{code}/stock/key", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Make a new stock key; it is shown once and any earlier key stops working")
    public ReadableStockKey newKey(@PathVariable String code) {
        MerchantStore store = adminStore(code, KEY_GROUPS);
        return stockImportFacade.newKey(store);
    }

    @DeleteMapping(value = "/private/store/{code}/stock/key")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove the store's stock key")
    public void removeKey(@PathVariable String code) {
        MerchantStore store = adminStore(code, KEY_GROUPS);
        stockImportFacade.removeKey(store);
    }

    @PutMapping(value = "/stock/{code}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Import stock counts by SKU with the store's stock key in the X-Stock-Key header")
    public ReadableStockImportResult importWithKey(@PathVariable String code,
            @RequestHeader(value = KEY_HEADER, required = false) String key,
            @RequestBody PersistableStockImport request) {
        MerchantStore store = storeOrNull(code);
        // One answer for an unknown store and a wrong key, so the key API does not tell which
        // store codes exist.
        if (store == null || !stockImportFacade.keyMatches(store, key)) {
            throw new UnauthorizedException("The stock key was not accepted for this store");
        }
        return stockImportFacade.importJson(store, request);
    }

    private MerchantStore adminStore(String code, List<String> groups) {
        String user = authorizationUtils.authenticatedUser();
        MerchantStore store = storeOrNull(code);
        if (store == null) {
            throw new ResourceNotFoundException("Store " + code + " not found");
        }
        authorizationUtils.authorizeUser(user, groups, store);
        return store;
    }

    private MerchantStore storeOrNull(String code) {
        try {
            return merchantStoreService.getByCode(code);
        } catch (ServiceException e) {
            return null;
        }
    }
}
