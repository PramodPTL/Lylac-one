package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A reviewer's request for changes, with a note for the author. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ArticleRejectionRequest implements Serializable {

	private static final long serialVersionUID = 1L;

	private String note;

	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
}
