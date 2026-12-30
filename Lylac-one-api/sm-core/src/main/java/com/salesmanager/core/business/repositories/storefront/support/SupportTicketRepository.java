package com.salesmanager.core.business.repositories.storefront.support;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.salesmanager.core.model.storefront.support.SupportTicket;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

	Optional<SupportTicket> findByNumber(String number);

	boolean existsByNumber(String number);

	Page<SupportTicket> findByStatus(SupportTicket.Status status, Pageable page);

	Page<SupportTicket> findByStatusNot(SupportTicket.Status status, Pageable page);
}
