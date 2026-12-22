package com.lylac.erp.entitlement.application;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.entitlement.domain.Plan;
import com.lylac.erp.entitlement.domain.Subscription;
import com.lylac.erp.entitlement.infrastructure.PlanRepository;
import com.lylac.erp.entitlement.infrastructure.SubscriptionRepository;

/** Which features a business may use today (plan V1.6). Checked by the API layer, also used for menus. */
@Service
public class EntitlementService {

	private final PlanRepository plans;
	private final SubscriptionRepository subscriptions;

	public EntitlementService(PlanRepository plans, SubscriptionRepository subscriptions) {
		this.plans = plans;
		this.subscriptions = subscriptions;
	}

	@Transactional(readOnly = true)
	public Set<String> features(Integer businessId) {
		Set<String> features = new HashSet<>();
		LocalDate today = LocalDate.now();
		for (Subscription s : subscriptions.findByBusinessIdOrderByStartsOnDesc(businessId)) {
			if (s.isActiveOn(today)) {
				plans.findById(s.getPlanCode()).map(Plan::getFeatures).ifPresent(features::addAll);
			}
		}
		return features;
	}

	/** Subscribes a newly activated business to the default plan. */
	@Transactional
	public void subscribeDefault(Integer businessId) {
		if (!subscriptions.findByBusinessIdOrderByStartsOnDesc(businessId).isEmpty()) {
			return;
		}
		Subscription s = new Subscription();
		s.setBusinessId(businessId);
		s.setPlanCode(ErpFeatures.DEFAULT_PLAN);
		s.setStartsOn(LocalDate.now());
		subscriptions.save(s);
	}

	/** Ends every active subscription of a business (used by tests and platform admins). */
	@Transactional
	public void suspend(Integer businessId) {
		for (Subscription s : subscriptions.findByBusinessIdOrderByStartsOnDesc(businessId)) {
			s.setStatus("SUSPENDED");
		}
	}

	@Transactional
	public void setPlan(Integer businessId, String planCode) {
		suspend(businessId);
		Subscription s = new Subscription();
		s.setBusinessId(businessId);
		s.setPlanCode(planCode);
		s.setStartsOn(LocalDate.now());
		subscriptions.save(s);
	}
}
