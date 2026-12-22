package com.lylac.erp.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.lylac.erp.common.domain.BusinessScopedEntity;
import com.lylac.erp.inventory.application.FefoAllocator;
import com.lylac.erp.inventory.application.FefoAllocator.Candidate;
import com.lylac.erp.inventory.application.FefoAllocator.Pick;
import com.lylac.erp.inventory.domain.BatchStatus;
import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;

class InventoryUnitTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

	@Test
	void fefoTakesTheEarliestExpiryFirstAndUndatedLast() {
		Candidate undated = candidate(1, null, BatchStatus.ACTIVE, 5);
		Candidate late = candidate(2, TODAY.plusYears(1), BatchStatus.ACTIVE, 5);
		Candidate soon = candidate(3, TODAY.plusMonths(2), BatchStatus.ACTIVE, 5);
		List<Pick> picks = FefoAllocator.allocate(List.of(undated, late, soon), 12, TODAY);
		assertEquals(List.of(3L, 2L, 1L), picks.stream().map(p -> p.batch().getId()).toList());
		assertEquals(List.of(5, 5, 2), picks.stream().map(Pick::quantity).toList());
	}

	@Test
	void expiredAndBlockedBatchesAreNeverUsed() {
		Candidate expired = candidate(1, TODAY.minusDays(1), BatchStatus.ACTIVE, 50);
		Candidate quarantined = candidate(2, TODAY.plusYears(1), BatchStatus.QUARANTINED, 50);
		Candidate recalled = candidate(3, TODAY.plusYears(1), BatchStatus.RECALLED, 50);
		Candidate good = candidate(4, TODAY, BatchStatus.ACTIVE, 3);
		List<Candidate> all = List.of(expired, quarantined, recalled, good);
		assertTrue(FefoAllocator.allocate(all, 4, TODAY).isEmpty(), "not enough sellable stock: nothing is taken");
		List<Pick> picks = FefoAllocator.allocate(all, 3, TODAY);
		assertEquals(1, picks.size());
		assertEquals(4L, picks.get(0).batch().getId(), "a batch expiring today can still be sold today");
	}

	@Test
	void reservedStockIsNotAvailableAgain() {
		Candidate c = candidate(1, TODAY.plusYears(1), BatchStatus.ACTIVE, 5);
		c.balance().apply(0, 4, 0);
		assertEquals(1, c.balance().available());
		assertTrue(FefoAllocator.allocate(List.of(c), 2, TODAY).isEmpty());
	}

	@Test
	void aBalanceNeverGoesNegativeOrOverReserved() {
		InventoryBalance b = new InventoryBalance();
		b.apply(5, 0, 0);
		assertThrows(IllegalStateException.class, () -> b.apply(-6, 0, 0));
		assertThrows(IllegalStateException.class, () -> b.apply(0, 6, 0));
		assertThrows(IllegalStateException.class, () -> b.apply(0, 0, -1));
		b.apply(0, 5, 0);
		assertThrows(IllegalStateException.class, () -> b.apply(-1, 0, 0), "on hand cannot drop below what is reserved");
		assertEquals(5, b.getOnHand());
		assertEquals(5, b.getReserved());
	}

	private static Candidate candidate(long id, LocalDate expiry, BatchStatus status, int onHand) {
		InventoryBatch batch = new InventoryBatch();
		setId(batch, id);
		batch.setExpiryDate(expiry);
		batch.setStatus(status);
		InventoryBalance balance = new InventoryBalance();
		balance.apply(onHand, 0, 0);
		return new Candidate(batch, balance);
	}

	private static void setId(BusinessScopedEntity entity, long id) {
		try {
			Field f = BusinessScopedEntity.class.getDeclaredField("id");
			f.setAccessible(true);
			f.set(entity, id);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
