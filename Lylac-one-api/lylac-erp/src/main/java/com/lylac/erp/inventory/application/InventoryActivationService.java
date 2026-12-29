package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.infrastructure.StoreProductQuery.StoreProductRow;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.inventory.domain.MovementType;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;

/**
 * Moves a business from v1 stock to batch inventory in one transaction (plan V2.7): every product's
 * v1 quantity in every branch becomes an opening batch with an OPENING movement, flagged for the
 * pharmacy to complete (batch number, expiry, cost), then the business switches to ERP inventory.
 * Totals stay the same; from then on there is one authoritative stock (baseline 13.1).
 */
@Service
public class InventoryActivationService {

	public record ActivationResult(int branches, int batches, long units) {
	}

	private final OrganisationService organisation;
	private final CatalogService catalog;
	private final InventoryService inventory;
	private final AuditService audit;

	public InventoryActivationService(OrganisationService organisation, CatalogService catalog,
			InventoryService inventory, AuditService audit) {
		this.organisation = organisation;
		this.catalog = catalog;
		this.inventory = inventory;
		this.audit = audit;
	}

	@Transactional
	public ActivationResult activate() {
		ErpContext c = ErpContextHolder.current();
		BusinessSettings settings = organisation.requireSettings(c.businessId());
		if (settings.isErpInventoryActive()) {
			throw ErpException.conflict("ALREADY_ACTIVE", "Batch inventory is already on");
		}
		String batchNo = "OPENING-" + LocalDate.now().toString().replace("-", "");
		int branches = 0;
		int created = 0;
		long units = 0;
		for (Branch b : organisation.branches(c.businessId())) {
			branches++;
			ErpContext branchContext = ErpContext.system(c.businessId(), b.getStoreId());
			for (StoreProductRow p : catalog.v1Stock(b.getStoreId())) {
				int quantity = p.v1Quantity() == null ? 0 : p.v1Quantity();
				if (quantity <= 0) {
					continue;
				}
				// the shop counts and prices online units; batches count base units (ADR 0051)
				int base = Math.multiplyExact(quantity, p.onlineFactor());
				BigDecimal price = p.price() == null ? BigDecimal.ZERO : ProductInfo.perBaseUnit(p.price(), p.onlineFactor());
				ErpContextHolder.callAs(branchContext, () -> {
					var m = inventory.receive(new InventoryService.BatchSpec(p.productId(), batchNo, null, null,
							BigDecimal.ZERO, price, price), base, MovementType.OPENING, "OPENING", null,
							"opening:" + p.productId());
					inventory.requireBatch(c.businessId(), m.getBatchId()).setDetailsIncomplete(true);
					return m;
				});
				created++;
				units += base;
			}
		}
		settings.setErpInventoryActive(true);
		audit.record("BusinessSettings", c.businessId(), "ERP_INVENTORY_ON", null,
				Map.of("batches", created, "units", units));
		return new ActivationResult(branches, created, units);
	}
}
