package com.salesmanager.core.model.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One promotional e-mail choice on a customer's account (customer frontend Phase 5b, decision
 * D11): for Lylac-One (no store) or for one pharmacy the customer is linked to. A missing row means
 * "no". Private to the customer. Schema in Flyway V29__customer_communication_preference.sql; the
 * one-row-per-choice rule is a pair of partial unique indexes there and a check in the service.
 */
@Entity
@Table(name = "CUSTOMER_COMMUNICATION_PREFERENCE", schema = "lylac_storefront")
public class CustomerCommunicationPreference {

	public enum Channel {
		EMAIL
	}

	public enum Category {
		PROMOTIONS
	}

	public enum Source {
		ACCOUNT_SETTINGS
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "CUSTOMER_COMMUNICATION_PREFERENCE_ID")
	private Long id;

	@Column(name = "CUSTOMER_ID", nullable = false)
	private Long customerId;

	/** The pharmacy, or null for Lylac-One itself. */
	@Column(name = "MERCHANT_ID")
	private Integer merchantId;

	@Enumerated(EnumType.STRING)
	@Column(name = "CHANNEL", nullable = false, length = 20)
	private Channel channel;

	@Enumerated(EnumType.STRING)
	@Column(name = "CATEGORY", nullable = false, length = 30)
	private Category category;

	@Column(name = "OPTED_IN", nullable = false)
	private boolean optedIn;

	/** The version of the consent wording the customer was shown. */
	@Column(name = "CONSENT_TEXT_VERSION", nullable = false, length = 40)
	private String consentTextVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "SOURCE", nullable = false, length = 30)
	private Source source;

	@Column(name = "UPDATED_AT", nullable = false)
	private Instant updatedAt;

	public Long getId() { return id; }
	public Long getCustomerId() { return customerId; }
	public void setCustomerId(Long customerId) { this.customerId = customerId; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public Channel getChannel() { return channel; }
	public void setChannel(Channel channel) { this.channel = channel; }
	public Category getCategory() { return category; }
	public void setCategory(Category category) { this.category = category; }
	public boolean isOptedIn() { return optedIn; }
	public void setOptedIn(boolean optedIn) { this.optedIn = optedIn; }
	public String getConsentTextVersion() { return consentTextVersion; }
	public void setConsentTextVersion(String consentTextVersion) { this.consentTextVersion = consentTextVersion; }
	public Source getSource() { return source; }
	public void setSource(Source source) { this.source = source; }
	public Instant getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
