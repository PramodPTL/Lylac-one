package com.salesmanager.shop.model.storefront.support;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** One page of tickets (ADR 0050). */
public class ReadableSupportTicketList implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<ReadableSupportTicket> tickets = new ArrayList<>();
	private long recordsTotal;
	private int totalPages;

	public List<ReadableSupportTicket> getTickets() { return tickets; }
	public void setTickets(List<ReadableSupportTicket> tickets) { this.tickets = tickets; }
	public long getRecordsTotal() { return recordsTotal; }
	public void setRecordsTotal(long recordsTotal) { this.recordsTotal = recordsTotal; }
	public int getTotalPages() { return totalPages; }
	public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
