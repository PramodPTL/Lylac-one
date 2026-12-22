package com.lylac.erp.accounting.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.accounting.application.PostingService.Leg;
import com.lylac.erp.accounting.application.PostingService.Posting;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.inventory.application.StockValueEvent;
import com.lylac.erp.inventory.application.StockValueListener;

/**
 * Perpetual inventory at batch cost (decision D25): every change in units held posts the stock
 * account against the matching account, in the same transaction as the stock change. Documents that
 * post their own stock lines (purchase invoices, purchase returns, transfers) are skipped here so
 * nothing is counted twice. Batches with no cost yet (opening stock before the pharmacy fills in
 * the cost) post nothing until the cost is corrected.
 */
@Component
public class StockValuationPosting implements StockValueListener {

	public static final String SOURCE = "INVENTORY_MOVEMENT";

	/** Reference types whose documents post their own stock lines. */
	static final Set<String> SELF_POSTING = Set.of("PURCHASE_INVOICE", "GOODS_RECEIPT", "PURCHASE_RETURN", "TRANSFER");

	private final PostingService posting;

	public StockValuationPosting(PostingService posting) {
		this.posting = posting;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void onStockValue(StockValueEvent e) {
		if (e.referenceType() != null && SELF_POSTING.contains(e.referenceType())) {
			return;
		}
		String counter = counterRole(e);
		if (counter == null) {
			return;
		}
		BigDecimal value = PostingService.money(e.value());
		if (value.signum() == 0) {
			return;
		}
		BigDecimal amount = value.abs();
		boolean up = value.signum() > 0;
		String key = e.movementId() != null ? "stock:" + e.movementId()
				: "stock-cost:" + e.batchId() + ":" + java.util.UUID.randomUUID();
		String narration = describe(e);
		List<Leg> legs = up
				? List.of(Leg.debit(PostingRoles.STOCK, amount, narration), Leg.credit(counter, amount, narration))
				: List.of(Leg.debit(counter, amount, narration), Leg.credit(PostingRoles.STOCK, amount, narration));
		ErpContext current = ErpContextHolder.current();
		ErpContext context = current.businessId().equals(e.businessId()) ? current
				: ErpContext.system(e.businessId(), e.branchId());
		ErpContextHolder.callAs(context, () -> posting.post(new Posting(e.branchId(), null, SOURCE,
				e.movementId() != null ? e.movementId() : e.batchId(), key, narration, legs)));
	}

	/** The account the stock value moves against, by movement type; null when no value moves. */
	static String counterRole(StockValueEvent e) {
		if ("COST_CORRECTION".equals(e.referenceType())) {
			return PostingRoles.OPENING_BALANCE;
		}
		return switch (e.type()) {
		case OPENING, RECEIPT -> PostingRoles.OPENING_BALANCE;
		case ADJUSTMENT -> PostingRoles.STOCK_ADJUSTMENT;
		case SALE, ISSUE, CUSTOMER_RETURN -> PostingRoles.COGS;
		case EXPIRY_WRITE_OFF, WRITE_OFF -> PostingRoles.STOCK_WRITE_OFF;
		case RESERVE, RELEASE, RESTOCK, TRANSFER_IN, TRANSFER_OUT, PURCHASE_RETURN -> null;
		};
	}

	private static String describe(StockValueEvent e) {
		String what = switch (e.type()) {
		case OPENING -> "Opening stock";
		case RECEIPT -> "Stock received";
		case ADJUSTMENT -> "Stock adjustment";
		case SALE, ISSUE -> "Cost of goods sold";
		case CUSTOMER_RETURN -> "Returned to stock (quarantine)";
		case EXPIRY_WRITE_OFF -> "Expired stock written off";
		case WRITE_OFF -> "Stock written off";
		default -> e.type().name();
		};
		if ("COST_CORRECTION".equals(e.referenceType())) {
			what = "Opening stock cost corrected";
		}
		return what + " (batch " + e.batchId() + ", " + e.units() + " units)";
	}
}
