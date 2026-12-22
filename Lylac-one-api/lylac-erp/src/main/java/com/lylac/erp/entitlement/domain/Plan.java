package com.lylac.erp.entitlement.domain;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

/** A plan Lylac-One offers pharmacies (platform data, plan V1.6). Prices wait for decision D4. */
@Entity
@Table(name = "erp_plan", schema = "lylac_erp")
public class Plan {

	@Id
	@Column(name = "code", length = 40)
	private String code;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "erp_plan_feature", schema = "lylac_erp", joinColumns = @JoinColumn(name = "plan_code"))
	@Column(name = "feature_code", nullable = false, length = 40)
	private Set<String> features = new HashSet<>();

	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public Set<String> getFeatures() { return features; }
}
