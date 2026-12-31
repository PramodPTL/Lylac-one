package com.lylac.erp.inventory.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.inventory.application.StockTransferService;
import com.lylac.erp.inventory.domain.StockTransfer;
import com.lylac.erp.inventory.domain.StockTransferLine;
import com.lylac.erp.organisation.application.OrganisationService;

/** Stock moved between branches (GST fix plan phase 9, R4): sent from this branch, received by the other. */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/inventory/transfers")
@RequiresFeature(ErpFeatures.INVENTORY)
@RequiresErpPermission(ErpPermissions.INVENTORY_VIEW)
public class StockTransferApi {

	public record LineView(int lineNo, Long productId, Long batchId, Long toBatchId, int quantity, BigDecimal unitCost,
			String hsnCode, BigDecimal taxableValue, BigDecimal gstRate, BigDecimal igst, BigDecimal cess, String taxCategory) {
		static LineView of(StockTransferLine l) {
			return new LineView(l.getLineNo(), l.getProductId(), l.getBatchId(), l.getToBatchId(), l.getQuantity(),
					l.getUnitCost(), l.getHsnCode(), l.getTaxableValue(), l.getGstRate(), l.getIgst(), l.getCess(),
					l.getTaxCategory());
		}
	}

	public record TransferView(Long id, String number, String kind, String status, Integer fromBranchId, Integer toBranchId,
			String fromGstin, String toGstin, String placeOfSupply, LocalDate transferDate, LocalDate receivedDate,
			BigDecimal taxableTotal, BigDecimal igst, BigDecimal cess, BigDecimal grandTotal, String itcStatus, String note,
			List<LineView> lines) {
		static TransferView of(StockTransfer t, boolean withLines) {
			return new TransferView(t.getId(), t.getNumber(), t.getKind(), t.getStatus(), t.getFromBranchId(),
					t.getToBranchId(), t.getFromGstin(), t.getToGstin(), t.getPlaceOfSupply(), t.getTransferDate(),
					t.getReceivedDate(), t.getTaxableTotal(), t.getIgst(), t.getCess(), t.getGrandTotal(), t.getItcStatus(),
					t.getNote(), withLines ? t.getLines().stream().map(LineView::of).toList() : null);
		}
	}

	private final StockTransferService transfers;
	private final OrganisationService organisation;

	public StockTransferApi(StockTransferService transfers, OrganisationService organisation) {
		this.transfers = transfers;
		this.organisation = organisation;
	}

	@GetMapping
	@Transactional(readOnly = true)
	public List<TransferView> list() {
		return transfers.list().stream().map(t -> TransferView.of(t, false)).toList();
	}

	@GetMapping("/{id}")
	@Transactional(readOnly = true)
	public TransferView get(@PathVariable Long id) {
		return TransferView.of(transfers.get(id), true);
	}

	/** Sends stock from this branch to another: a delivery challan within one GSTIN, a tax invoice between two. */
	@PostMapping
	@RequiresErpPermission(ErpPermissions.INVENTORY_ADJUST)
	@Transactional
	public TransferView send(@RequestBody StockTransferService.TransferInput in) {
		requireErpInventory();
		return TransferView.of(transfers.send(in), true);
	}

	/** The receiving branch accepts the stock. */
	@PostMapping("/{id}/receive")
	@RequiresErpPermission(ErpPermissions.INVENTORY_ADJUST)
	@Transactional
	public TransferView receive(@PathVariable Long id) {
		requireErpInventory();
		return TransferView.of(transfers.receive(id), true);
	}

	private void requireErpInventory() {
		if (!organisation.requireSettings(ErpContextHolder.current().businessId()).isErpInventoryActive()) {
			throw ErpException.conflict("ERP_INVENTORY_OFF", "Switch on batch inventory first");
		}
	}
}
