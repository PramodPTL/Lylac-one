package com.salesmanager.core.model.storefront.directory;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A pharmacy that agreed to be listed on Lylac-One's own pages /medicines and /pharmacies (brand
 * site plan, module 6.1). No row means not listed. Schema in Flyway V53__store_directory.sql.
 */
@Entity
@Table(name = "STORE_DIRECTORY_LISTING", schema = "lylac_storefront")
public class StoreDirectoryListing {

	@Id
	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	@Column(name = "LISTED_AT", nullable = false)
	private Instant listedAt;

	/** The user who agreed for the pharmacy. */
	@Column(name = "LISTED_BY", nullable = false, length = 100)
	private String listedBy;

	protected StoreDirectoryListing() {
	}

	public StoreDirectoryListing(Integer merchantId, Instant listedAt, String listedBy) {
		this.merchantId = merchantId;
		this.listedAt = listedAt;
		this.listedBy = listedBy;
	}

	public Integer getMerchantId() { return merchantId; }
	public Instant getListedAt() { return listedAt; }
	public String getListedBy() { return listedBy; }
}
