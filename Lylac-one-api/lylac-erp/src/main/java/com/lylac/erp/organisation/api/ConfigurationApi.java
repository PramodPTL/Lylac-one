package com.lylac.erp.organisation.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.organisation.domain.GstScheme;

/** Business ERP settings (baseline 5.16). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/configuration")
public class ConfigurationApi {

	private final OrganisationService organisation;

	public ConfigurationApi(OrganisationService organisation) {
		this.organisation = organisation;
	}

	public record SettingsView(String legalName, int financialYearStartMonth, GstScheme gstScheme, String gstin,
			String stateCode, String currency, boolean erpInventoryActive, boolean prescriptionEnforced,
			boolean creditSalesEnabled, int maxDiscountPercent, int expiryAlertDays, int countVarianceLimit) {
		static SettingsView of(BusinessSettings s) {
			return new SettingsView(s.getLegalName(), s.getFinancialYearStartMonth(), s.getGstScheme(), s.getGstin(),
					s.getStateCode(), s.getCurrency(), s.isErpInventoryActive(), s.isPrescriptionEnforced(),
					s.isCreditSalesEnabled(), s.getMaxDiscountPercent(), s.getExpiryAlertDays(),
					s.getCountVarianceLimit());
		}
	}

	@GetMapping
	public SettingsView get() {
		return SettingsView.of(organisation.requireSettings(ErpContextHolder.current().businessId()));
	}

	@PutMapping
	@RequiresErpPermission(ErpPermissions.CONFIG_MANAGE)
	public SettingsView update(@RequestBody SettingsView change) {
		BusinessSettings s = new BusinessSettings();
		s.setLegalName(change.legalName());
		s.setGstScheme(change.gstScheme());
		s.setGstin(change.gstin());
		s.setFinancialYearStartMonth(change.financialYearStartMonth());
		s.setPrescriptionEnforced(change.prescriptionEnforced());
		s.setCreditSalesEnabled(change.creditSalesEnabled());
		s.setMaxDiscountPercent(change.maxDiscountPercent());
		s.setExpiryAlertDays(change.expiryAlertDays());
		s.setCountVarianceLimit(change.countVarianceLimit());
		return SettingsView.of(organisation.updateSettings(ErpContextHolder.current().businessId(), s));
	}
}
