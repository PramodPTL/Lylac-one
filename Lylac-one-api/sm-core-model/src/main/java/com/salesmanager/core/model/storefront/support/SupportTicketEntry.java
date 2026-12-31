package com.salesmanager.core.model.storefront.support;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An answer to the visitor, or a note only Lylac-One sees. Entries are added, never changed. */
@Entity
@Table(name = "SUPPORT_TICKET_ENTRY", schema = "lylac_storefront")
public class SupportTicketEntry {

	public enum Kind {
		REPLY, NOTE
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "TICKET_ID", nullable = false)
	private Long ticketId;

	@Enumerated(EnumType.STRING)
	@Column(name = "KIND", nullable = false, length = 8)
	private Kind kind;

	@Column(name = "AUTHOR", nullable = false, length = 100)
	private String author;

	@Column(name = "MESSAGE", nullable = false, length = 4000)
	private String message;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	protected SupportTicketEntry() {
	}

	public SupportTicketEntry(Long ticketId, Kind kind, String author, String message, Instant createdAt) {
		this.ticketId = ticketId;
		this.kind = kind;
		this.author = author;
		this.message = message;
		this.createdAt = createdAt;
	}

	public Long getId() { return id; }
	public Long getTicketId() { return ticketId; }
	public Kind getKind() { return kind; }
	public String getAuthor() { return author; }
	public String getMessage() { return message; }
	public Instant getCreatedAt() { return createdAt; }
}
