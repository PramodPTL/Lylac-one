package com.salesmanager.shop.model.storefront.offer;

/** An offer for the pharmacy's staff: every field, with its uses so far and whether money fields are locked. */
public class ReadableOffer extends PersistableOffer {

	private Long id;
	private int usedCount;
	/** True once the offer has been used: value, kind, minimum and maximum can no longer change. */
	private boolean locked;
	/** True while customers can use it now. */
	private boolean live;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public int getUsedCount() { return usedCount; }
	public void setUsedCount(int usedCount) { this.usedCount = usedCount; }
	public boolean isLocked() { return locked; }
	public void setLocked(boolean locked) { this.locked = locked; }
	public boolean isLive() { return live; }
	public void setLive(boolean live) { this.live = live; }
}
