package com.lylac.erp.purchasing.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.catalog.application.CatalogService;
import com.lylac.erp.documents.application.DocumentContent;
import com.lylac.erp.documents.application.DocumentContent.Field;
import com.lylac.erp.documents.application.DocumentService;
import com.lylac.erp.documents.domain.ErpDocument;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.purchasing.domain.PurchaseInvoice;
import com.lylac.erp.purchasing.domain.PurchaseInvoiceLine;
import com.lylac.erp.purchasing.domain.Supplier;

/**
 * The pharmacy's own record of a supplier's bill as it was received (V9.4): frozen when the bill is
 * received, so the scan of the paper bill can be attached to it and both kept together.
 */
@Component
public class PurchaseDocuments {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy");

	private final SupplierService suppliers;
	private final CatalogService catalog;
	private final OrganisationService organisation;
	private final DocumentService documents;

	public PurchaseDocuments(SupplierService suppliers, CatalogService catalog, OrganisationService organisation,
			DocumentService documents) {
		this.suppliers = suppliers;
		this.catalog = catalog;
		this.organisation = organisation;
		this.documents = documents;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public ErpDocument issue(PurchaseInvoice i) {
		Supplier supplier = suppliers.get(i.getBusinessId(), i.getSupplierId());
		BusinessSettings s = organisation.requireSettings(i.getBusinessId());
		Branch branch = organisation.branch(i.getBusinessId(), i.getBranchId());
		List<List<String>> rows = new ArrayList<>();
		BigDecimal tax = BigDecimal.ZERO;
		for (PurchaseInvoiceLine l : i.getLines()) {
			tax = tax.add(l.getTax().tax());
			rows.add(List.of(String.valueOf(l.getLineNo()), catalog.product(i.getBusinessId(), l.getProductId()).name(),
					l.getBatchNo(), l.getExpiryDate() == null ? "-" : l.getExpiryDate().format(DateTimeFormatter.ofPattern("MM/yy")),
					String.valueOf(l.getQuantity()), String.valueOf(l.getFreeQuantity()), money(l.getRate()),
					money(l.getTax().getTaxableValue()), money(l.getTax().tax()), money(l.getTax().total())));
		}
		DocumentContent content = new DocumentContent(s.getLegalName() == null ? branch.getName() : s.getLegalName(),
				List.of(branch.getName() + (i.getOwnGstin() == null ? "" : "  |  GSTIN " + i.getOwnGstin())),
				"PURCHASE BILL (RECORD OF SUPPLIER'S BILL)",
				List.of(Field.of("Our number", i.getNumber()), Field.of("Supplier", supplier.getName()
						+ (supplier.getGstin() == null ? "" : "  GSTIN " + supplier.getGstin())),
						Field.of("Supplier's bill", i.getSupplierInvoiceNo()),
						Field.of("Bill date", i.getInvoiceDate().format(DAY)),
						Field.of("Due", i.getDueDate() == null ? "-" : i.getDueDate().format(DAY))),
				List.of("#", "Item", "Batch", "Expiry", "Qty", "Free", "Rate", "Taxable", "GST", "Amount"),
				List.of(0.6f, 4f, 1.5f, 1.2f, 0.8f, 0.8f, 1.2f, 1.4f, 1.3f, 1.5f), 4, List.of(1, 4, 9), rows,
				List.of(Field.of("Taxable value", money(i.getTaxableTotal())), Field.of("GST", money(tax)),
						Field.of("Round off", money(i.getRoundOff())),
						new Field("Total (Rs.)", money(i.getGrandTotal()), true)),
				List.of("Recorded from the supplier's bill. Attach a scan of the paper bill to keep both together."));
		return documents.issue(new DocumentService.Issue(ErpDocument.PURCHASE_BILL, "PURCHASE_INVOICE", i.getId(),
				i.getBranchId(), i.getNumber(), i.getInvoiceDate(), supplier.getName(), i.getGrandTotal(), content));
	}

	private static String money(BigDecimal v) {
		return v == null ? "0.00" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}
}
