package com.lylac.erp.entitlement.application;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.entitlement.domain.Plan;
import com.lylac.erp.entitlement.infrastructure.PlanRepository;

/**
 * Makes sure the default plan exists and has every feature. The PostgreSQL migration seeds it too;
 * this covers the H2 test database, whose tables Hibernate builds.
 */
@Component
public class PlanSeeder implements ApplicationRunner {

	private final PlanRepository plans;

	public PlanSeeder(PlanRepository plans) {
		this.plans = plans;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		Plan plan = plans.findById(ErpFeatures.DEFAULT_PLAN).orElseGet(() -> {
			Plan p = new Plan();
			p.setCode(ErpFeatures.DEFAULT_PLAN);
			p.setName("ERP, all features");
			return p;
		});
		if (!plan.getFeatures().containsAll(ErpFeatures.ALL)) {
			plan.getFeatures().addAll(ErpFeatures.ALL);
			plans.save(plan);
		}
	}
}
