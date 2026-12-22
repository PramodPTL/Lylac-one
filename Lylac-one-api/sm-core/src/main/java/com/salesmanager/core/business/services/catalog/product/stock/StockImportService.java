package com.salesmanager.core.business.services.catalog.product.stock;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.order.orderproduct.OrderProductRepository;
import com.salesmanager.core.business.repositories.storefront.stock.StoreStockCountRepository;
import com.salesmanager.core.business.repositories.storefront.stock.StoreStockSettingsRepository;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.storefront.StoreStockCount;
import com.salesmanager.core.model.storefront.StoreStockSettings;

/**
 * Stock import by SKU (ADR 0022). A pharmacy sends the quantity it counted for each SKU and when
 * it counted. The store's stock row for that SKU is set to the count less what orders placed after
 * the count took. A count older than the last one imported for a SKU is ignored, and an import
 * never creates products.
 *
 * <p>It also keeps the store's stock key: a random key that the store's own software sends with its
 * counts. Only its SHA-256 hash is stored, so the key is shown once, when it is made.
 */
@Service
public class StockImportService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StockImportService.class);

    /** Orders in these statuses gave their stock back, so they are not taken off a count. */
    private static final Set<OrderStatus> STOCK_RETURNED = EnumSet.of(OrderStatus.CANCELED, OrderStatus.REFUNDED);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final ProductService productService;
    private final OrderProductRepository orderProductRepository;
    private final StoreStockCountRepository countRepository;
    private final StoreStockSettingsRepository settingsRepository;

    /** v2 ERP batch inventory, when the store's business uses it; absent without lylac-erp. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.salesmanager.core.business.services.order.inventory.ErpInventoryHook erpInventory;

    public StockImportService(ProductService productService, OrderProductRepository orderProductRepository,
            StoreStockCountRepository countRepository, StoreStockSettingsRepository settingsRepository) {
        this.productService = productService;
        this.orderProductRepository = orderProductRepository;
        this.countRepository = countRepository;
        this.settingsRepository = settingsRepository;
    }

    /** Sets the stock of each SKU in the import. See the class comment. */
    @Transactional
    public StockImportResult importCounts(MerchantStore store, Date countedAt, List<StockCount> counts)
            throws ServiceException {
        if (store == null || countedAt == null || counts == null) {
            throw new ServiceException(ServiceException.EXCEPTION_VALIDATION, "A store, a count time and counts are needed");
        }
        List<String> updated = new ArrayList<>();
        List<String> older = new ArrayList<>();
        List<String> notFound = new ArrayList<>();
        List<String> noStockRow = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        int line = 0;
        for (StockCount count : counts) {
            line++;
            String sku = count == null ? null : StringUtils.trimToNull(count.sku());
            if (sku == null) {
                invalid.add("Line " + line + ": no SKU");
                continue;
            }
            if (count.quantity() == null || count.quantity() < 0) {
                invalid.add("Line " + line + ", " + sku + ": the quantity must be a whole number, 0 or more");
                continue;
            }
            if (!seen.add(sku)) {
                invalid.add("Line " + line + ", " + sku + ": this SKU is already on an earlier line");
                continue;
            }

            Product product = product(sku, store);
            if (product == null) {
                notFound.add(sku);
                continue;
            }
            ProductAvailability row = ProductStock.row(product, store);
            if (row == null) {
                noStockRow.add(sku);
                continue;
            }

            Optional<StoreStockCount> last = countRepository.findByStoreIdAndSku(store.getId(), sku);
            if (last.isPresent() && last.get().getCountedAt().after(countedAt)) {
                older.add(sku);
                continue;
            }

            long orderedSince = orderProductRepository.quantityOrderedSince(store.getId(), sku, countedAt,
                    STOCK_RETURNED);
            int quantity = (int) Math.max(0, count.quantity() - orderedSince);
            if (erpInventory != null && erpInventory.manages(store)) {
                // ERP stores: the count becomes adjustment movements on batches (ADR 0029)
                erpInventory.applyCount(store, product, quantity, countedAt);
            } else {
                row.setProductQuantity(quantity);
                productService.update(product);
            }

            StoreStockCount record = last.orElseGet(StoreStockCount::new);
            record.setMerchantStore(store);
            record.setSku(sku);
            record.setQuantity(count.quantity());
            record.setCountedAt(countedAt);
            record.setDateModified(new Date());
            countRepository.save(record);
            updated.add(sku);
        }

        LOGGER.info("Stock import for store {}: {} lines, {} set, {} older, {} not found, {} without stock row, {} invalid",
                store.getCode(), counts.size(), updated.size(), older.size(), notFound.size(), noStockRow.size(),
                invalid.size());
        return new StockImportResult(counts.size(), updated, older, notFound, noStockRow, invalid);
    }

    /** The store's product with this SKU, or null when the store does not sell it. */
    private Product product(String sku, MerchantStore store) {
        try {
            Product product = productService.getBySku(sku, store);
            if (product == null || product.getMerchantStore() == null
                    || !store.getId().equals(product.getMerchantStore().getId())) {
                return null;
            }
            return product;
        } catch (ServiceException notFound) {
            return null;
        }
    }

    /** The store's stock settings, or empty when the store has none yet. */
    @Transactional(readOnly = true)
    public Optional<StoreStockSettings> settings(MerchantStore store) {
        return settingsRepository.findByStoreId(store.getId());
    }

    /** The quantity below which the storefront says "low stock", or null when the store set none. */
    @Transactional(readOnly = true)
    public Integer lowStockThreshold(MerchantStore store) {
        return settings(store).map(StoreStockSettings::getLowStockThreshold).orElse(null);
    }

    /** Sets the low-stock quantity; null turns the "low stock" label off. */
    @Transactional
    public StoreStockSettings setLowStockThreshold(MerchantStore store, Integer threshold) throws ServiceException {
        if (threshold != null && threshold < 0) {
            throw new ServiceException(ServiceException.EXCEPTION_VALIDATION, "The low stock level must be 0 or more");
        }
        StoreStockSettings settings = settingsFor(store);
        settings.setLowStockThreshold(threshold);
        settings.setDateModified(new Date());
        return settingsRepository.save(settings);
    }

    /**
     * Makes a new stock key for the store and returns it. Any earlier key stops working. Only the
     * key's hash is kept.
     */
    @Transactional
    public String newKey(MerchantStore store) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String key = "lsk_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        StoreStockSettings settings = settingsFor(store);
        settings.setApiKeyHash(hash(key));
        settings.setApiKeyCreated(new Date());
        settings.setDateModified(new Date());
        settingsRepository.save(settings);
        LOGGER.info("New stock key for store {}", store.getCode());
        return key;
    }

    /** Removes the store's stock key, so its software can no longer send counts. */
    @Transactional
    public void removeKey(MerchantStore store) {
        settingsRepository.findByStoreId(store.getId()).ifPresent(settings -> {
            settings.setApiKeyHash(null);
            settings.setApiKeyCreated(null);
            settings.setDateModified(new Date());
            settingsRepository.save(settings);
            LOGGER.info("Stock key removed for store {}", store.getCode());
        });
    }

    /** True when the key is this store's current stock key. */
    @Transactional(readOnly = true)
    public boolean keyMatches(MerchantStore store, String key) {
        if (store == null || StringUtils.isBlank(key)) {
            return false;
        }
        String stored = settingsRepository.findByStoreId(store.getId()).map(StoreStockSettings::getApiKeyHash)
                .orElse(null);
        if (stored == null) {
            return false;
        }
        return MessageDigest.isEqual(stored.getBytes(StandardCharsets.US_ASCII),
                hash(key.trim()).getBytes(StandardCharsets.US_ASCII));
    }

    private StoreStockSettings settingsFor(MerchantStore store) {
        return settingsRepository.findByStoreId(store.getId()).orElseGet(() -> {
            StoreStockSettings created = new StoreStockSettings();
            created.setMerchantStore(store);
            return created;
        });
    }

    static String hash(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
