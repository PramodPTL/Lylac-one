package com.salesmanager.shop.model.customer.notification;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** PUT /api/v1/auth/customer/preferences: the whole set of choices and the consent version shown. */
public class PersistableCommunicationPreferences implements Serializable {

	private static final long serialVersionUID = 1L;

	private String consentTextVersion;
	private List<Choice> preferences = new ArrayList<>();

	public static class Choice implements Serializable {
		private static final long serialVersionUID = 1L;
		/** A store code, or null for Lylac-One. */
		private String store;
		private String channel;
		private String category;
		private Boolean optedIn;

		public String getStore() { return store; }
		public void setStore(String store) { this.store = store; }
		public String getChannel() { return channel; }
		public void setChannel(String channel) { this.channel = channel; }
		public String getCategory() { return category; }
		public void setCategory(String category) { this.category = category; }
		public Boolean getOptedIn() { return optedIn; }
		public void setOptedIn(Boolean optedIn) { this.optedIn = optedIn; }
	}

	public String getConsentTextVersion() { return consentTextVersion; }
	public void setConsentTextVersion(String consentTextVersion) { this.consentTextVersion = consentTextVersion; }
	public List<Choice> getPreferences() { return preferences; }
	public void setPreferences(List<Choice> preferences) { this.preferences = preferences; }
}
