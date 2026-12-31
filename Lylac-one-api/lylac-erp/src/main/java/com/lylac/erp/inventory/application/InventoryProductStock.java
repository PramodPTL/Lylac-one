package com.lylac.erp.inventory.application;

import org.springframework.stereotype.Component;

import com.lylac.erp.catalog.application.ProductStock;
import com.lylac.erp.inventory.infrastructure.InventoryBalanceRepository;
import com.lylac.erp.inventory.infrastructure.InventoryMovementRepository;
import com.lylac.erp.organisation.application.OrganisationService;

/** Tells the catalogue about batch stock, and keeps the shop's quantity in step with the packs (ADR 0051). */
@Component
public class InventoryProductStock implements ProductStock {

	private final InventoryBalanceRepository balances;
	private final InventoryMovementRepository movements;
	private final InventoryService inventory;
	private final OrganisationService organisation;

	public InventoryProductStock(InventoryBalanceRepository balances, InventoryMovementRepository movements,
			InventoryService inventory, OrganisationService organisation) {
		this.balances = balances;
		this.movements = movements;
		this.inventory = inventory;
		this.organisation = organisation;
	}

	@Override
	public long held(Integer businessId, Integer branchId, Long productId) {
		return balances.ofProduct(businessId, branchId, productId).stream()
				.mapToLong(b -> (long) b.getOnHand() + b.getQuarantined()).sum();
	}

	@Override
	public boolean moved(Integer businessId, Integer branchId, Long productId) {
		return movements.existsByBusinessIdAndBranchIdAndProductId(businessId, branchId, productId);
	}

	@Override
	public void unitsChanged(Integer businessId, Integer branchId, Long productId) {
		// without batch inventory the shop's quantity is the pharmacy's own figure
		if (organisation.settings(businessId).map(s -> s.isErpInventoryActive()).orElse(false)) {
			inventory.refreshProjection(businessId, branchId, productId);
		}
	}
}
