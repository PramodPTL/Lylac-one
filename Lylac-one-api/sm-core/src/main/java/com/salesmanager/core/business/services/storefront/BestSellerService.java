package com.salesmanager.core.business.services.storefront;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.storefront.sales.BestSellerRepository;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * A store's best sellers (storefront plan §7.3): products ordered there in the last 90 days,
 * cancelled and refunded orders left out, counted by distinct customers, at least 5 of them. The
 * count is never shown. Below the threshold a small shop could reveal what one person bought.
 *
 * <p>Worked out at most every 15 minutes per store, in this server's memory: correct with several
 * servers, only slightly different ages.
 */
@Service
public class BestSellerService {

  public static final int DAYS = 90;
  public static final long MINIMUM_CUSTOMERS = 5;
  private static final Duration KEEP = Duration.ofMinutes(15);
  private static final List<OrderStatus> LEFT_OUT = List.of(OrderStatus.CANCELED, OrderStatus.REFUNDED);

  private record Entry(Instant at, List<String> skus) {}

  private final BestSellerRepository repository;
  private final Clock clock;
  private final Map<Integer, Entry> cache = new ConcurrentHashMap<>();

  @Autowired
  public BestSellerService(BestSellerRepository repository) {
    this(repository, Clock.systemUTC());
  }

  BestSellerService(BestSellerRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  /** The SKUs, best first. Empty when no product reaches the threshold. */
  @Transactional(readOnly = true)
  public List<String> getSkus(MerchantStore store) {
    Instant now = clock.instant();
    Entry entry = cache.get(store.getId());
    if (entry == null || !now.isBefore(entry.at().plus(KEEP))) {
      Date since = Date.from(now.minus(Duration.ofDays(DAYS)));
      entry = new Entry(now, List.copyOf(
          repository.skusByDistinctCustomers(store.getId(), since, LEFT_OUT, MINIMUM_CUSTOMERS)));
      cache.put(store.getId(), entry);
    }
    return entry.skus();
  }

  /** Forgets the stored lists, so the next read is fresh (tests). */
  public void forget() {
    cache.clear();
  }
}
