package com.salesmanager.shop.store.facade.storefront;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.storefront.PublicFormText;
import com.salesmanager.core.business.services.storefront.lead.PharmacyLeadService;
import com.salesmanager.core.model.storefront.lead.PharmacyLead;
import com.salesmanager.core.model.storefront.lead.PharmacyLead.Status;
import com.salesmanager.shop.model.storefront.lead.PersistablePharmacyLead;
import com.salesmanager.shop.model.storefront.lead.PharmacyLeadUpdate;
import com.salesmanager.shop.model.storefront.lead.ReadablePharmacyLead;
import com.salesmanager.shop.model.storefront.lead.ReadablePharmacyLeadList;

/** Demo requests for the API (brand site plan, module 3.1). */
@Component
public class PharmacyLeadFacade {

	private final PharmacyLeadService leads;

	public PharmacyLeadFacade(PharmacyLeadService leads) {
		this.leads = leads;
	}

	/** Saves the request, unless the hidden field shows that a program sent it. */
	public void create(PersistablePharmacyLead body) {
		if (body.getWebsite() != null && !body.getWebsite().isBlank()) {
			return;
		}
		leads.create(body.getName(), body.getPharmacyName(), body.getCity(), body.getPhone(), body.getBestTime());
	}

	private static Status status(String value) {
		return value == null || value.isBlank() ? null
				: PublicFormText.choice(Status.class, value, null, "LEAD_STATUS", "status");
	}

	public ReadablePharmacyLeadList list(String status, int page, int count) {
		Page<PharmacyLead> found = leads.list(status(status), page, count);
		ReadablePharmacyLeadList list = new ReadablePharmacyLeadList();
		list.setLeads(found.stream().map(PharmacyLeadFacade::view).toList());
		list.setRecordsTotal(found.getTotalElements());
		list.setTotalPages(found.getTotalPages());
		return list;
	}

	public ReadablePharmacyLead update(Long id, PharmacyLeadUpdate body) {
		return view(leads.update(id, status(body.getStatus()), body.getNote()));
	}

	private static ReadablePharmacyLead view(PharmacyLead lead) {
		ReadablePharmacyLead view = new ReadablePharmacyLead();
		view.setId(lead.getId());
		view.setName(lead.getName());
		view.setPharmacyName(lead.getPharmacyName());
		view.setCity(lead.getCity());
		view.setPhone(lead.getPhone());
		view.setBestTime(lead.getBestTime().name());
		view.setStatus(lead.getStatus().name());
		view.setNote(lead.getNote());
		view.setCreatedAt(lead.getCreatedAt().toString());
		view.setUpdatedAt(lead.getUpdatedAt().toString());
		return view;
	}
}
