package com.lylac.erp.entitlement.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.entitlement.domain.Plan;

public interface PlanRepository extends JpaRepository<Plan, String> {
}
