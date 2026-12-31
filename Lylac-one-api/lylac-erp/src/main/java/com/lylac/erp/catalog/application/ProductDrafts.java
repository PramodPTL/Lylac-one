package com.lylac.erp.catalog.application;

/** What the catalogue needs to know of purchase bills not yet received; the purchasing module answers. */
public interface ProductDrafts {

	/** Whether a draft bill of the business has a line for the product (its quantities are in the base unit). */
	boolean inOpenDraft(Integer businessId, Long productId);
}
