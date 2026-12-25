package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** The reviewer as the public sees them: name and qualification; never the registration number. */
public class ReadableArticleReviewer implements Serializable {

	private static final long serialVersionUID = 1L;

	private String name;
	private String qualification;

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getQualification() { return qualification; }
	public void setQualification(String qualification) { this.qualification = qualification; }
}
