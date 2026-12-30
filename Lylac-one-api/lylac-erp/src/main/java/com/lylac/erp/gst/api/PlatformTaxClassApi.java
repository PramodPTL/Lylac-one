package com.lylac.erp.gst.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.common.security.PlatformEndpoint;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.gst.api.TaxClassViews.ClassView;
import com.lylac.erp.gst.api.TaxClassViews.EndRate;
import com.lylac.erp.gst.api.TaxClassViews.NewClass;
import com.lylac.erp.gst.api.TaxClassViews.NewRate;
import com.lylac.erp.gst.api.TaxClassViews.RateView;
import com.lylac.erp.gst.application.TaxClassService;
import com.lylac.erp.platform.application.PlatformAccess;
import com.lylac.erp.platform.application.PlatformPermissions;

/**
 * The platform's one list of GST tax classes and their dated rates (GST fix plan phase 2, ADR 0053). Only platform
 * admins edit it; pharmacy users get 404 here and read the list under {@code /gst/tax-classes}.
 */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/platform/tax-classes")
@PlatformEndpoint
public class PlatformTaxClassApi {

	private final TaxClassService taxClasses;
	private final PlatformAccess access;

	public PlatformTaxClassApi(TaxClassService taxClasses, PlatformAccess access) {
		this.taxClasses = taxClasses;
		this.access = access;
	}

	@GetMapping
	public List<ClassView> list() {
		return taxClasses.list().stream().map(ClassView::of).toList();
	}

	@PostMapping
	public ClassView create(@RequestBody NewClass c) {
		access.require(PlatformPermissions.TAX_CLASSES_MANAGE);
		taxClasses.createClass(c.code(), c.name(), c.hsnPrefixes());
		return one(c.code());
	}

	@PutMapping("/{id}")
	public ClassView update(@PathVariable Long id, @RequestBody NewClass c) {
		access.require(PlatformPermissions.TAX_CLASSES_MANAGE);
		var t = taxClasses.updateClass(id, c.name(), c.hsnPrefixes(), c.active() == null || c.active());
		return one(t.getCode());
	}

	/** Adds a rate from a date; a rate not yet in force on the same date is corrected. */
	@PostMapping("/{id}/rates")
	public RateView addRate(@PathVariable Long id, @RequestBody NewRate r) {
		access.require(PlatformPermissions.TAX_CLASSES_MANAGE);
		return RateView.of(taxClasses.addRate(id, r.rate(), r.cessRate(), r.category(), r.effectiveFrom(), r.note()));
	}

	/** Ends a rate in force, today or later. */
	@PostMapping("/rates/{rateId}/end")
	public RateView endRate(@PathVariable Long rateId, @RequestBody EndRate e) {
		access.require(PlatformPermissions.TAX_CLASSES_MANAGE);
		return RateView.of(taxClasses.endRate(rateId, e.effectiveTo()));
	}

	private ClassView one(String code) {
		return taxClasses.list().stream().filter(v -> v.taxClass().getCode().equalsIgnoreCase(code.trim()))
				.findFirst().map(ClassView::of).orElseThrow();
	}
}
