package com.salesmanager.shop.model.storefront.lead;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** One page of demo requests (ADR 0050). */
public class ReadablePharmacyLeadList implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<ReadablePharmacyLead> leads = new ArrayList<>();
	private long recordsTotal;
	private int totalPages;

	public List<ReadablePharmacyLead> getLeads() { return leads; }
	public void setLeads(List<ReadablePharmacyLead> leads) { this.leads = leads; }
	public long getRecordsTotal() { return recordsTotal; }
	public void setRecordsTotal(long recordsTotal) { this.recordsTotal = recordsTotal; }
	public int getTotalPages() { return totalPages; }
	public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
