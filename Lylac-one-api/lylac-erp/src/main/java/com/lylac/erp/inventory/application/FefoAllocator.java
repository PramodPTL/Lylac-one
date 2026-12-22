package com.lylac.erp.inventory.application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.lylac.erp.inventory.domain.InventoryBalance;
import com.lylac.erp.inventory.domain.InventoryBatch;

/**
 * First expiry, first out (plan V2.6): takes from the sellable batch that expires first. Batches
 * that are expired, quarantined, recalled or written off are never used (baseline 13.6). A batch with
 * unknown expiry (v1 opening stock) comes after every dated batch.
 */
public final class FefoAllocator {

	public record Pick(InventoryBatch batch, InventoryBalance balance, int quantity) {
	}

	public record Candidate(InventoryBatch batch, InventoryBalance balance) {
	}

	private FefoAllocator() {
	}

	public static final Comparator<InventoryBatch> ORDER = Comparator
			.comparing(InventoryBatch::getExpiryDate, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(InventoryBatch::getId);

	/** The batches to take {@code quantity} from, or an empty list when there is not enough. */
	public static List<Pick> allocate(List<Candidate> candidates, int quantity, LocalDate today) {
		List<Candidate> sellable = new ArrayList<>(candidates.stream()
				.filter(c -> c.batch().isSellableOn(today) && c.balance().available() > 0).toList());
		sellable.sort(Comparator.comparing(Candidate::batch, ORDER));
		List<Pick> picks = new ArrayList<>();
		int left = quantity;
		for (Candidate c : sellable) {
			if (left == 0) {
				break;
			}
			int take = Math.min(left, c.balance().available());
			picks.add(new Pick(c.batch(), c.balance(), take));
			left -= take;
		}
		return left == 0 ? picks : List.of();
	}
}
