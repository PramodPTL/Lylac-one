package com.salesmanager.shop.store.controller.stock;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.stock.StockCount;
import com.salesmanager.core.business.services.catalog.product.stock.StockImportResult;
import com.salesmanager.core.business.services.catalog.product.stock.StockImportService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.StoreStockSettings;
import com.salesmanager.shop.model.catalog.stock.PersistableStockImport;
import com.salesmanager.shop.model.catalog.stock.ReadableStockImportResult;
import com.salesmanager.shop.model.catalog.stock.ReadableStockKey;
import com.salesmanager.shop.model.catalog.stock.ReadableStockSettings;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/** Stock import by SKU (ADR 0022) for the admin API and the store's stock key API. */
@Component
public class StockImportFacade {

    /** The most lines one import takes; a bigger file is sent in parts. */
    public static final int MAX_LINES = 5000;

    /** A count time this far ahead of the server's clock is still taken, for clock drift. */
    private static final Duration CLOCK_DRIFT = Duration.ofMinutes(5);

    private final StockImportService stockImportService;

    public StockImportFacade(StockImportService stockImportService) {
        this.stockImportService = stockImportService;
    }

    public ReadableStockImportResult importJson(MerchantStore store, PersistableStockImport request) {
        if (request == null || request.getItems() == null) {
            throw badRequest("Send the counts as items, each with a sku and a quantity.");
        }
        List<StockCount> counts = request.getItems().stream()
                .map(item -> item == null ? new StockCount(null, null) : new StockCount(item.getSku(), item.getQuantity()))
                .collect(Collectors.toList());
        return importCounts(store, request.getCountedAt(), counts);
    }

    public ReadableStockImportResult importCsv(MerchantStore store, String countedAt, String csv) {
        return importCounts(store, countedAt, StockCsv.read(csv));
    }

    private ReadableStockImportResult importCounts(MerchantStore store, String countedAt, List<StockCount> counts) {
        if (counts.isEmpty()) {
            throw badRequest("The import has no lines.");
        }
        if (counts.size() > MAX_LINES) {
            throw badRequest("Send at most " + MAX_LINES + " lines at a time. This import has " + counts.size() + ".");
        }
        Instant counted = countedAt(countedAt);
        try {
            StockImportResult result = stockImportService.importCounts(store, Date.from(counted), counts);
            ReadableStockImportResult readable = new ReadableStockImportResult();
            readable.setCountedAt(counted.toString());
            readable.setReceived(result.received());
            readable.setUpdated(result.updated().size());
            readable.setOlderThanLastCount(result.olderThanLastCount());
            readable.setNotFound(result.notFound());
            readable.setNoStockRow(result.noStockRow());
            readable.setInvalid(result.invalid());
            return readable;
        } catch (ServiceException e) {
            throw new ServiceRuntimeException("Stock import failed for store " + store.getCode(), e);
        }
    }

    /** The count time: an ISO-8601 time with its offset, or now when it is left out. */
    static Instant countedAt(String value) {
        Instant now = Instant.now();
        if (StringUtils.isBlank(value)) {
            return now;
        }
        Instant counted;
        try {
            counted = OffsetDateTime.parse(value.trim()).toInstant();
        } catch (DateTimeParseException e) {
            throw badRequest("countedAt must be a time with its offset, such as 2026-12-18T09:30:00+05:30.");
        }
        if (counted.isAfter(now.plus(CLOCK_DRIFT))) {
            throw badRequest("countedAt is in the future.");
        }
        return counted;
    }

    public ReadableStockSettings settings(MerchantStore store) {
        return readable(stockImportService.settings(store).orElse(null));
    }

    public ReadableStockSettings setLowStockThreshold(MerchantStore store, Integer threshold) {
        try {
            return readable(stockImportService.setLowStockThreshold(store, threshold));
        } catch (ServiceException e) {
            throw badRequest("The low stock level must be 0 or more.");
        }
    }

    public ReadableStockKey newKey(MerchantStore store) {
        ReadableStockKey key = new ReadableStockKey();
        key.setKey(stockImportService.newKey(store));
        key.setCreated(new Date());
        return key;
    }

    public void removeKey(MerchantStore store) {
        stockImportService.removeKey(store);
    }

    public boolean keyMatches(MerchantStore store, String key) {
        return stockImportService.keyMatches(store, key);
    }

    private static ReadableStockSettings readable(StoreStockSettings settings) {
        ReadableStockSettings readable = new ReadableStockSettings();
        if (settings != null) {
            readable.setLowStockThreshold(settings.getLowStockThreshold());
            readable.setKeySet(settings.getApiKeyHash() != null);
            readable.setKeyCreated(settings.getApiKeyCreated());
        }
        return readable;
    }

    private static ServiceRuntimeException badRequest(String message) {
        return new ServiceRuntimeException("400", message);
    }
}
