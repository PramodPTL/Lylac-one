package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.gst.domain.ProductTaxClass;
import com.lylac.erp.organisation.application.OrganisationService;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * GST rules of the store admin's pharmacy card (GST fix plan phase 2, P2): for a pharmacy on the ERP, a product
 * of a GST-registered business needs an HSN code, and the card may put the product in a tax class. A store not on
 * the ERP keeps the card as it was.
 */
@Component
public class StoreProductGst {

	/** A product's tax class in force today, for the card. */
	public record CurrentClass(Long taxClassId, String code, String name) {
	}

	private final OrganisationService organisation;
	private final TaxClassService taxClasses;

	public StoreProductGst(OrganisationService organisation, TaxClassService taxClasses) {
		this.organisation = organisation;
		this.taxClasses = taxClasses;
	}

	/** Refuses details the GST rules do not allow, before they are saved. */
	@Transactional(readOnly = true)
	public void check(MerchantStore store, String hsnCode, BigDecimal gstRate, Long taxClassId) {
		Optional<Integer> business = erpBusiness(store);
		if (business.isEmpty()) {
			if (taxClassId != null) {
				throw ErpException.invalid("Tax classes are for pharmacies on the ERP");
			}
			return;
		}
		if (taxClasses.registered(business.get()) && TaxClassService.hsn(hsnCode) == null) {
			throw ErpException.invalid("Enter the HSN code: this pharmacy is registered for GST");
		}
		if (taxClassId != null && !taxClasses.requireClass(taxClassId).isActive()) {
			throw ErpException.invalid("This tax class is switched off");
		}
	}

	/** After the card is saved: puts the product in the chosen class from today, when one was chosen and it changed. */
	@Transactional
	public void apply(MerchantStore store, Long productId, Long taxClassId, String hsnCode) {
		Optional<Integer> business = erpBusiness(store);
		if (business.isEmpty() || taxClassId == null) {
			return;
		}
		Integer b = business.get();
		ErpContextHolder.callAs(ErpContext.system(b, store.getId()), () -> {
			ProductTaxClass now = taxClasses.currentClasses(b, List.of(productId)).get(productId);
			String hsn = TaxClassService.hsn(hsnCode);
			if (now == null || !now.getTaxClassId().equals(taxClassId) || !java.util.Objects.equals(now.getHsnCode(), hsn)) {
				taxClasses.assign(b, List.of(productId), taxClassId, hsn, null);
			}
			return null;
		});
	}

	/** The product's class in force today, if the store is on the ERP and the product has one. */
	@Transactional(readOnly = true)
	public Optional<CurrentClass> current(MerchantStore store, Long productId) {
		return erpBusiness(store).map(b -> taxClasses.currentClasses(b, List.of(productId)).get(productId))
				.map(a -> taxClasses.requireClass(a.getTaxClassId()))
				.map(c -> new CurrentClass(c.getId(), c.getCode(), c.getName()));
	}

	private Optional<Integer> erpBusiness(MerchantStore store) {
		if (store == null || store.getId() == null) {
			return Optional.empty();
		}
		Integer business = OrganisationService.businessOf(store).getId();
		return organisation.settings(business).map(s -> business);
	}
}
