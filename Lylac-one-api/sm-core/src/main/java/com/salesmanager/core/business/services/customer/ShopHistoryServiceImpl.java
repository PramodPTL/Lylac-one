package com.salesmanager.core.business.services.customer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.repositories.customer.ShopHistoryRepository;
import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.model.customer.ShopHistory;
import com.salesmanager.core.model.customer.ShopHistoryEntry;

/**
 * Writes are upserts that only move a time forward, portable across PostgreSQL and H2. Each step
 * has its own transaction, because PostgreSQL aborts a transaction after a constraint violation.
 */
@Service("shopHistoryService")
public class ShopHistoryServiceImpl implements ShopHistoryService {

	private final ShopHistoryRepository repository;
	private final TransactionTemplate write;
	private final TransactionTemplate read;

	public ShopHistoryServiceImpl(ShopHistoryRepository repository,
			@Qualifier("transactionManager") PlatformTransactionManager transactionManager) {
		this.repository = repository;
		this.write = new TransactionTemplate(transactionManager);
		this.write.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		this.read = new TransactionTemplate(transactionManager);
		this.read.setReadOnly(true);
	}

	@Override
	public void record(Long customerId, Integer merchantId, Instant at, Instant notAfter) {
		// The column keeps microseconds; a finer time would compare unequal to its stored self.
		Instant time = at.truncatedTo(ChronoUnit.MICROS);
		Instant limit = notAfter.truncatedTo(ChronoUnit.MICROS);
		if (touch(customerId, merchantId, time, limit) || exists(customerId, merchantId)) {
			// Updated, or the row is newer than the limit (cooldown, or an older event).
			return;
		}
		try {
			write.executeWithoutResult(
					status -> repository.saveAndFlush(new ShopHistory(customerId, merchantId, time)));
		} catch (DataIntegrityViolationException lostRace) {
			// Another request inserted the row first.
			touch(customerId, merchantId, time, limit);
		}
	}

	private boolean touch(Long customerId, Integer merchantId, Instant at, Instant notAfter) {
		return write.execute(status -> repository.touch(customerId, merchantId, at, notAfter)) > 0;
	}

	private boolean exists(Long customerId, Integer merchantId) {
		return read.execute(status -> repository.existsByCustomerIdAndMerchantId(customerId, merchantId));
	}

	@Override
	public Page<ShopHistoryEntry> list(Long customerId, int page, int count) {
		return read.execute(status -> repository.findRecent(customerId, StoreAvailability.HIDDEN_STATUSES,
				PageRequest.of(page, count)));
	}

	@Override
	public List<ShopHistoryEntry> findStores(Collection<String> codes) {
		List<String> upper = codes.stream().map(code -> code.toUpperCase(Locale.ROOT)).distinct().toList();
		if (upper.isEmpty()) {
			return List.of();
		}
		return read.execute(status -> repository.findStores(upper, StoreAvailability.HIDDEN_STATUSES));
	}
}
