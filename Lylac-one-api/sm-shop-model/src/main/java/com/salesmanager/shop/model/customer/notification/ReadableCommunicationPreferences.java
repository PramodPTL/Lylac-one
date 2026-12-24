package com.salesmanager.shop.model.customer.notification;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * The customer's promotional e-mail choices (customer frontend 5.4, D11): one for Lylac-One and
 * one for each pharmacy they used, off unless they turned it on, and the consent wording that
 * goes with them.
 */
public class ReadableCommunicationPreferences implements Serializable {

	private static final long serialVersionUID = 1L;

	private String consentTextVersion;
	private String consentText;
	/** True while the consent wording is a placeholder that has not been approved. */
	private boolean consentTextPlaceholder;
	private List<Choice> preferences = new ArrayList<>();

	public static class Choice implements Serializable {
		private static final long serialVersionUID = 1L;
		/** The pharmacy, or null for Lylac-One. */
		private ReadableOrderEvent.EventStore store;
		private String channel;
		private String category;
		private boolean optedIn;
		/** When the customer last changed this choice; null while it was never set. */
		private String updatedAt;

		public ReadableOrderEvent.EventStore getStore() { return store; }
		public void setStore(ReadableOrderEvent.EventStore store) { this.store = store; }
		public String getChannel() { return channel; }
		public void setChannel(String channel) { this.channel = channel; }
		public String getCategory() { return category; }
		public void setCategory(String category) { this.category = category; }
		public boolean isOptedIn() { return optedIn; }
		public void setOptedIn(boolean optedIn) { this.optedIn = optedIn; }
		public String getUpdatedAt() { return updatedAt; }
		public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
	}

	public String getConsentTextVersion() { return consentTextVersion; }
	public void setConsentTextVersion(String consentTextVersion) { this.consentTextVersion = consentTextVersion; }
	public String getConsentText() { return consentText; }
	public void setConsentText(String consentText) { this.consentText = consentText; }
	public boolean isConsentTextPlaceholder() { return consentTextPlaceholder; }
	public void setConsentTextPlaceholder(boolean consentTextPlaceholder) { this.consentTextPlaceholder = consentTextPlaceholder; }
	public List<Choice> getPreferences() { return preferences; }
	public void setPreferences(List<Choice> preferences) { this.preferences = preferences; }
}
