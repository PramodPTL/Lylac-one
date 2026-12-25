package com.salesmanager.core.model.storefront.analytics;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/**
 * One daily counter (storefront plan R6, V35): a store, a day in India time, an event and what it was
 * about. Nothing in it names a person. The index on store and day is in V35.
 */
@Entity
@IdClass(StorefrontDailyCount.Key.class)
@Table(name = "storefront_daily_count", schema = "lylac_storefront")
public class StorefrontDailyCount {

	@Id
	@Column(name = "merchant_id", nullable = false)
	private Integer merchantId;

	@Id
	// quoted: DAY is a keyword in H2
	@Column(name = "\"day\"", nullable = false)
	private LocalDate day;

	@Id
	@Column(name = "event", nullable = false, length = 30)
	private String event;

	@Id
	@Column(name = "target_type", nullable = false, length = 20)
	private String targetType = "";

	@Id
	@Column(name = "target_id", nullable = false, length = 120)
	private String targetId = "";

	@Column(name = "count", nullable = false)
	private long count;

	public Integer getMerchantId() {
		return merchantId;
	}

	public LocalDate getDay() {
		return day;
	}

	public String getEvent() {
		return event;
	}

	public String getTargetType() {
		return targetType;
	}

	public String getTargetId() {
		return targetId;
	}

	public long getCount() {
		return count;
	}

	/** The counter's key: every column but the count. */
	public static class Key implements Serializable {
		private static final long serialVersionUID = 1L;
		private Integer merchantId;
		private LocalDate day;
		private String event;
		private String targetType;
		private String targetId;

		public Key() {
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof Key key)) {
				return false;
			}
			return Objects.equals(merchantId, key.merchantId) && Objects.equals(day, key.day)
					&& Objects.equals(event, key.event) && Objects.equals(targetType, key.targetType)
					&& Objects.equals(targetId, key.targetId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(merchantId, day, event, targetType, targetId);
		}
	}
}
