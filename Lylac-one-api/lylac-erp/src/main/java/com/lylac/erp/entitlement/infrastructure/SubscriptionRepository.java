package com.lylac.erp.entitlement.infrastructure;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.entitlement.domain.Subscription;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

	List<Subscription> findByBusinessIdOrderByStartsOnDesc(Integer businessId);
}
