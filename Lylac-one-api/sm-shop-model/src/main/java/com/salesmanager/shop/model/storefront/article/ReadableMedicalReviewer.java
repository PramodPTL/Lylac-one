package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A medical reviewer for Lylac-One's screens, registration number included. */
public class ReadableMedicalReviewer implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String name;
	private String qualification;
	private String registrationNo;
	private String council;
	private boolean verified;
	private String verifiedAt;
	private boolean active;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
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
	public String getVerifiedAt() { return verifiedAt; }
	public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
