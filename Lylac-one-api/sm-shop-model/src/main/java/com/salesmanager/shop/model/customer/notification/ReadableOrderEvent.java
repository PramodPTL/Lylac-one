package com.salesmanager.shop.model.customer.notification;

import java.io.Serializable;

/** One status change of one of the customer's orders (customer frontend 5.2). No staff comments. */
public class ReadableOrderEvent implements Serializable {

	private static final long serialVersionUID = 1L;

	/** The status history row's id; newer changes have larger ids. */
	private long id;
	private long orderId;
	private EventStore store;
	private String status;
	/** When the change was recorded, as an ISO-8601 instant. */
	private String at;

	public static class EventStore implements Serializable {
		private static final long serialVersionUID = 1L;
		private String code;
		private String name;
		private String slug;

		public EventStore() {
		}

		public EventStore(String code, String name, String slug) {
			this.code = code;
			this.name = name;
			this.slug = slug;
		}

		public String getCode() { return code; }
		public void setCode(String code) { this.code = code; }
		public String getName() { return name; }
		public void setName(String name) { this.name = name; }
		public String getSlug() { return slug; }
		public void setSlug(String slug) { this.slug = slug; }
	}

	public long getId() { return id; }
	public void setId(long id) { this.id = id; }
	public long getOrderId() { return orderId; }
	public void setOrderId(long orderId) { this.orderId = orderId; }
	public EventStore getStore() { return store; }
	public void setStore(EventStore store) { this.store = store; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getAt() { return at; }
	public void setAt(String at) { this.at = at; }
}
