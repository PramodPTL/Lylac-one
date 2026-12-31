package com.salesmanager.core.business.repositories.storefront.support;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.salesmanager.core.model.storefront.support.SupportTicketEntry;

public interface SupportTicketEntryRepository extends JpaRepository<SupportTicketEntry, Long> {

	List<SupportTicketEntry> findByTicketIdOrderById(Long ticketId);

	List<SupportTicketEntry> findByTicketIdAndKindOrderById(Long ticketId, SupportTicketEntry.Kind kind);
}
