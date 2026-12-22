package com.lylac.erp.sales.domain;

import java.math.BigDecimal;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A pharmacy's own customer record (plan V6.5, D10): walk-in, a named regular, or an online shopper
 * linked to their platform account. Never shown to another pharmacy. Credit is off unless both the
 * business and the account allow it.
 */
@Entity
@Table(name = "erp_customer_account", schema = "lylac_erp")
public class CustomerAccount extends BusinessScopedEntity {

	@Column(name = "name", nullable = false, length = 160)
	private String name;

	@Column(name = "phone", length = 20)
	private String phone;

	@Column(name = "email", length = 120)
	private String email;

	@Column(name = "gstin", length = 15)
	private String gstin;

	@Column(name = "state_code", length = 2)
	private String stateCode;

	/** The platform (storefront) customer this account belongs to, for online orders. */
	@Column(name = "platform_customer_id")
	private Long platformCustomerId;

	@Column(name = "walk_in", nullable = false, updatable = false)
	private boolean walkIn;

	@Column(name = "credit_allowed", nullable = false)
	private boolean creditAllowed;

	@Column(name = "credit_limit", nullable = false, precision = 18, scale = 2)
	private BigDecimal creditLimit = BigDecimal.ZERO;

	@Column(name = "credit_days", nullable = false)
	private int creditDays = 30;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getGstin() { return gstin; }
	public void setGstin(String gstin) { this.gstin = gstin; }
	public String getStateCode() { return stateCode; }
	public void setStateCode(String stateCode) { this.stateCode = stateCode; }
	public Long getPlatformCustomerId() { return platformCustomerId; }
	public void setPlatformCustomerId(Long platformCustomerId) { this.platformCustomerId = platformCustomerId; }
	public boolean isWalkIn() { return walkIn; }
	public void setWalkIn(boolean walkIn) { this.walkIn = walkIn; }
	public boolean isCreditAllowed() { return creditAllowed; }
	public void setCreditAllowed(boolean creditAllowed) { this.creditAllowed = creditAllowed; }
	public BigDecimal getCreditLimit() { return creditLimit; }
	public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }
	public int getCreditDays() { return creditDays; }
	public void setCreditDays(int creditDays) { this.creditDays = creditDays; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
