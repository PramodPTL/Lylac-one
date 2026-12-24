package com.salesmanager.shop.model.customer.saved;

import java.io.Serializable;

/** What an import did: products added, already on the list, and left out (unknown, not offered or list full). */
public class SavedProductImportResult implements Serializable {

	private static final long serialVersionUID = 1L;

	private int added;
	private int alreadySaved;
	private int skipped;

	public int getAdded() { return added; }
	public void setAdded(int added) { this.added = added; }
	public int getAlreadySaved() { return alreadySaved; }
	public void setAlreadySaved(int alreadySaved) { this.alreadySaved = alreadySaved; }
	public int getSkipped() { return skipped; }
	public void setSkipped(int skipped) { this.skipped = skipped; }
}
