package com.lylac.erp.organisation.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * ERP view of a branch (plan V1.2). A branch is a MerchantStore (decision D2): the business's own
 * store (the head branch) or one of its child stores. This row adds what the ERP needs.
 */
@Entity
@Table(name = "erp_branch", schema = "lylac_erp")
public class Branch extends BusinessScopedEntity {

	/** The branch's MerchantStore id; also the branch id used on every branch-scoped record. */
	@Column(name = "store_id", nullable = false, unique = true, updatable = false)
	private Integer storeId;

	/** Short code used in document numbers (decision D28), for example "MAIN" or "BR2". */
	@Column(name = "code", nullable = false, length = 10)
	private String code;

	/** At most three characters, for GST document numbers such as MN1/SI26/000042 (GST fix plan S3). */
	@Column(name = "short_code", nullable = false, length = 3)
	private String shortCode;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	/** GST state code for place of supply (plan V4.1). */
	@Column(name = "state_code", length = 2)
	private String stateCode;

	/** The GST registration of the branch's state (ADR 0054); null while the business has none there. */
	@Column(name = "registration_id")
	private Long registrationId;

	@Column(name = "head_branch", nullable = false)
	private boolean head;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	/** Hours an unconfirmed online order keeps its reservation (decision D7, default 24). */
	@Column(name = "reservation_timeout_hours", nullable = false)
	private int reservationTimeoutHours = 24;

	public Integer getStoreId() { return storeId; }
	public void setStoreId(Integer storeId) { this.storeId = storeId; }
	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getShortCode() { return shortCode; }
	public void setShortCode(String shortCode) { this.shortCode = shortCode; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getStateCode() { return stateCode; }
	public void setStateCode(String stateCode) { this.stateCode = stateCode; }
	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public boolean isHead() { return head; }
	public void setHead(boolean head) { this.head = head; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
	public int getReservationTimeoutHours() { return reservationTimeoutHours; }
	public void setReservationTimeoutHours(int h) { this.reservationTimeoutHours = h; }
}
