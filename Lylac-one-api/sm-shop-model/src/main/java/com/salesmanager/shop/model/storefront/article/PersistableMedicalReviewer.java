package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A medical reviewer as Lylac-One enters them after checking the registration. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PersistableMedicalReviewer implements Serializable {

	private static final long serialVersionUID = 1L;

	private String name;
	private String qualification;
	private String registrationNo;
	private String council;
	private boolean verified;
	private boolean active;

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getQualification() { return qualification; }
	public void setQualification(String qualification) { this.qualification = qualification; }
	public String getRegistrationNo() { return registrationNo; }
	public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
	public String getCouncil() { return council; }
	public void setCouncil(String council) { this.council = council; }
	public boolean isVerified() { return verified; }
	public void setVerified(boolean verified) { this.verified = verified; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
