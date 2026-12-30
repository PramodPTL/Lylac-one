package com.lylac.erp.gst.domain;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * A kind of goods with its dated GST rates (GST fix plan phase 2, ADR 0053), for example "Medicine, standard".
 * One platform list for every pharmacy; only a platform admin edits it. Named by kind, not by percentage, so a
 * rate change changes the class and its products stay where they are.
 */
@Entity(name = "ErpTaxClass")
@Table(name = "erp_tax_class", schema = "lylac_erp")
public class TaxClass {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "code", nullable = false, length = 40, unique = true)
	private String code;

	@Column(name = "name", nullable = false, length = 120)
	private String name;

	/** HSN code beginnings the class is suggested for, comma separated; a suggestion is never applied by itself. */
	@Column(name = "hsn_prefixes", length = 400)
	private String hsnPrefixes;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	/** The longest of its HSN beginnings the code starts with, or 0 when none does. */
	public int matchLength(String hsn) {
		if (hsn == null || hsnPrefixes == null) {
			return 0;
		}
		return prefixes().stream().filter(hsn::startsWith).mapToInt(String::length).max().orElse(0);
	}

	public List<String> prefixes() {
		return hsnPrefixes == null ? List.of()
				: Arrays.stream(hsnPrefixes.split(",")).map(String::trim).filter(p -> !p.isEmpty()).toList();
	}

	public Long getId() { return id; }
	public Instant getCreatedAt() { return createdAt; }
	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getHsnPrefixes() { return hsnPrefixes; }
	public void setHsnPrefixes(String hsnPrefixes) { this.hsnPrefixes = hsnPrefixes; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
