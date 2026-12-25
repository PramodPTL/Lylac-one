package com.salesmanager.shop.model.storefront.analytics;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Body of {@code POST /api/v1/store/events} (ADR 0048): up to 20 events, each an event name and
 * what it was about. Any other field, such as an e-mail address, a customer or session id, is
 * noted here and refused with 400, so nothing personal can be sent.
 */
public class PersistableStorefrontEvents implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<Event> events = new ArrayList<>();
	@JsonIgnore
	private final Set<String> unknownFields = new TreeSet<>();

	public List<Event> getEvents() {
		return events;
	}

	public void setEvents(List<Event> events) {
		this.events = events;
	}

	@JsonAnySetter
	public void unknown(String name, Object value) {
		unknownFields.add(name);
	}

	/** Fields the request carried that this API does not take, its events' included. */
	@JsonIgnore
	public Set<String> getUnknownFields() {
		Set<String> all = new TreeSet<>(unknownFields);
		if (events != null) {
			for (Event event : events) {
				if (event != null) {
					all.addAll(event.unknownFields);
				}
			}
		}
		return all;
	}

	/** One event: {@code event} and, where the event has one, {@code target}. */
	public static class Event implements Serializable {

		private static final long serialVersionUID = 1L;

		private String event;
		private String target;
		@JsonIgnore
		private final Set<String> unknownFields = new TreeSet<>();

		public String getEvent() {
			return event;
		}

		public void setEvent(String event) {
			this.event = event;
		}

		public String getTarget() {
			return target;
		}

		public void setTarget(String target) {
			this.target = target;
		}

		@JsonAnySetter
		public void unknown(String name, Object value) {
			unknownFields.add(name);
		}
	}
}
