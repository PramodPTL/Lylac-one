package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.data.domain.Page;

import com.salesmanager.core.business.services.customer.ShopHistoryService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.customer.InteractionType;
import com.salesmanager.core.model.customer.ShopHistoryEntry;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/** The shop history rules: one row per customer and store, cooldown, ordering (ADR 0025). */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class ShopHistoryServiceIntegrationTest extends ServicesTestSupport {

  private static final Instant T0 = Instant.parse("2026-12-20T10:00:00Z");
  /** Ids no other test uses: history rows need no customer row on H2. */
  private static final AtomicLong CUSTOMERS = new AtomicLong(900_000);

  @Autowired
  private ShopHistoryService history;
  @Autowired
  private MerchantStoreService merchantStoreService;

  @Test
  void aViewMovesTheTimeOnlyAfterTheCooldownAndCartAndOrderAlways() throws Exception {
    long customer = CUSTOMERS.incrementAndGet();
    Integer store = store(STORE_A).getId();

    record(customer, store, InteractionType.PRODUCT_VIEW, T0);
    record(customer, store, InteractionType.PRODUCT_VIEW, plus(2));
    assertEquals(T0, only(customer).lastInteractionAt());

    record(customer, store, InteractionType.PRODUCT_VIEW, plus(5));
    assertEquals(plus(5), only(customer).lastInteractionAt());
    record(customer, store, InteractionType.PRODUCT_VIEW, plus(11));
    assertEquals(plus(11), only(customer).lastInteractionAt());

    record(customer, store, InteractionType.ADD_TO_CART, plus(12));
    assertEquals(plus(12), only(customer).lastInteractionAt());
    record(customer, store, InteractionType.ORDER_PLACED, plus(13));
    assertEquals(plus(13), only(customer).lastInteractionAt());

    // An older event never moves the time back.
    record(customer, store, InteractionType.ORDER_PLACED, plus(1));
    assertEquals(plus(13), only(customer).lastInteractionAt());
  }

  @Test
  void newestStoreFirstAndTiesByLatestRow() throws Exception {
    ensureStoreB();
    long customer = CUSTOMERS.incrementAndGet();
    record(customer, store(STORE_A).getId(), InteractionType.ADD_TO_CART, plus(1));
    record(customer, store(STORE_B).getId(), InteractionType.ADD_TO_CART, T0);
    assertEquals(List.of(STORE_A, STORE_B), codes(history.list(customer, 0, 5)));

    record(customer, store(STORE_B).getId(), InteractionType.ADD_TO_CART, plus(1));
    assertEquals(List.of(STORE_B, STORE_A), codes(history.list(customer, 0, 5)));

    Page<ShopHistoryEntry> second = history.list(customer, 1, 1);
    assertEquals(List.of(STORE_A), codes(second));
    assertEquals(2, second.getTotalElements());
    assertEquals(2, second.getTotalPages());
  }

  @Test
  void hiddenStoresAreLeftOutButKeepTheirRow() throws Exception {
    ensureStoreB();
    long customer = CUSTOMERS.incrementAndGet();
    record(customer, store(STORE_A).getId(), InteractionType.ADD_TO_CART, T0);
    record(customer, store(STORE_B).getId(), InteractionType.ADD_TO_CART, plus(1));
    try {
      setLifecycle("Suspended", null);
      assertHidden(customer);
      setLifecycle(null, new Date());
      assertHidden(customer);
    } finally {
      setLifecycle(null, null);
    }
    assertEquals(List.of(STORE_B, STORE_A), codes(history.list(customer, 0, 5)));
  }

  @Test
  void parallelWritesLeaveOneRowAndNoError() throws Exception {
    long customer = CUSTOMERS.incrementAndGet();
    Integer store = store(STORE_A).getId();

    // First a race to insert the row, then a race to update it.
    parallel(i -> record(customer, store, InteractionType.ADD_TO_CART, T0));
    assertEquals(T0, only(customer).lastInteractionAt());
    parallel(i -> record(customer, store, InteractionType.PRODUCT_VIEW, plus(10)));
    assertEquals(plus(10), only(customer).lastInteractionAt());
  }

  private void parallel(java.util.function.IntConsumer task) throws Exception {
    int threads = 8;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<CompletableFuture<Void>> runs = new ArrayList<>();
      for (int i = 0; i < threads; i++) {
        int n = i;
        runs.add(CompletableFuture.runAsync(() -> {
          try {
            start.await();
          } catch (InterruptedException e) {
            throw new IllegalStateException(e);
          }
          task.accept(n);
        }, pool));
      }
      start.countDown();
      CompletableFuture.allOf(runs.toArray(new CompletableFuture[0])).join();
    } finally {
      pool.shutdownNow();
    }
  }

  private void record(long customer, Integer store, InteractionType type, Instant at) {
    history.record(customer, store, at, ShopHistoryService.notAfter(type, at));
  }

  private ShopHistoryEntry only(long customer) {
    Page<ShopHistoryEntry> page = history.list(customer, 0, 5);
    assertEquals(1, page.getTotalElements());
    return page.getContent().get(0);
  }

  private void assertHidden(long customer) {
    Page<ShopHistoryEntry> page = history.list(customer, 0, 5);
    assertEquals(List.of(STORE_A), codes(page));
    assertEquals(1, page.getTotalElements());
  }

  private void setLifecycle(String status, Date deletedAt) throws Exception {
    MerchantStore store = store(STORE_B);
    store.setStatus(status);
    store.setDeletedAt(deletedAt);
    merchantStoreService.saveOrUpdate(store);
  }

  private MerchantStore store(String code) throws Exception {
    return merchantStoreService.getByCode(code);
  }

  private static List<String> codes(Page<ShopHistoryEntry> page) {
    return page.getContent().stream().map(ShopHistoryEntry::storeCode).toList();
  }

  private static Instant plus(int minutes) {
    return T0.plus(Duration.ofMinutes(minutes));
  }
}
