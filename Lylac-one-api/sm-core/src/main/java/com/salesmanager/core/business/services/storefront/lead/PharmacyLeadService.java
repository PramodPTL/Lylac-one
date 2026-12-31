package com.salesmanager.core.business.services.storefront.lead;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.business.repositories.storefront.lead.PharmacyLeadRepository;
import com.salesmanager.core.business.services.storefront.PublicFormText;
import com.salesmanager.core.model.storefront.lead.PharmacyLead;
import com.salesmanager.core.model.storefront.lead.PharmacyLead.BestTime;
import com.salesmanager.core.model.storefront.lead.PharmacyLead.Status;

/** Demo requests from pharmacies: anyone may send one, only the platform admin reads them. */
@Service
public class PharmacyLeadService {

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final PharmacyLeadRepository leads;

	public PharmacyLeadService(PharmacyLeadRepository leads) {
		this.leads = leads;
	}

	@Transactional
	public PharmacyLead create(String name, String pharmacyName, String city, String phone, String bestTime) {
		PharmacyLead lead = new PharmacyLead();
		lead.setName(PublicFormText.required(name, 120, "LEAD_NAME", "name"));
		lead.setPharmacyName(PublicFormText.required(pharmacyName, 160, "LEAD_PHARMACY", "pharmacy name"));
		lead.setCity(PublicFormText.required(city, 80, "LEAD_CITY", "city"));
		lead.setPhone(PublicFormText.phone(phone, "LEAD_PHONE"));
		lead.setBestTime(PublicFormText.choice(BestTime.class, bestTime, BestTime.ANY, "LEAD_BEST_TIME", "time to call"));
		Instant now = Instant.now();
		lead.setCreatedAt(now);
		lead.setUpdatedAt(now);
		return leads.save(lead);
	}

	/** Newest first; a null status lists every request. */
	@Transactional(readOnly = true)
	public Page<PharmacyLead> list(Status status, int page, int count) {
		PageRequest request = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, count), 200), NEWEST_FIRST);
		return status == null ? leads.findAll(request) : leads.findByStatus(status, request);
	}

	/** Changes the status, the note or both; a null leaves that one as it is, and an empty note clears it. */
	@Transactional
	public PharmacyLead update(Long id, Status status, String note) {
		PharmacyLead lead = leads.findById(id).orElseThrow(
				() -> new StorefrontRuleException(Reason.NOT_FOUND, "LEAD_NOT_FOUND", "Demo request not found."));
		if (status != null) {
			lead.setStatus(status);
		}
		if (note != null) {
			lead.setNote(PublicFormText.optional(note, 1000, "LEAD_NOTE", "note"));
		}
		lead.setUpdatedAt(Instant.now());
		return leads.save(lead);
	}
}
