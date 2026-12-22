package com.lylac.erp.entitlement.domain;

import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A business's subscription to a plan (plan V1.6). Status ACTIVE grants the plan's features. */
@Entity
@Table(name = "erp_subscription", schema = "lylac_erp")
public class Subscription extends BusinessScopedEntity {

	@Column(name = "plan_code", nullable = false, length = 40)
	private String planCode;

	@Column(name = "status", nullable = false, length = 20)
	private String status = "ACTIVE";

	@Column(name = "starts_on", nullable = false)
	private LocalDate startsOn;

	@Column(name = "ends_on")
	private LocalDate endsOn;

	public String getPlanCode() { return planCode; }
	public void setPlanCode(String planCode) { this.planCode = planCode; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public LocalDate getStartsOn() { return startsOn; }
	public void setStartsOn(LocalDate startsOn) { this.startsOn = startsOn; }
	public LocalDate getEndsOn() { return endsOn; }
	public void setEndsOn(LocalDate endsOn) { this.endsOn = endsOn; }

	public boolean isActiveOn(LocalDate day) {
		return "ACTIVE".equals(status) && !startsOn.isAfter(day) && (endsOn == null || !endsOn.isBefore(day));
	}
}
