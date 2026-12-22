package com.lylac.erp.inventory.application;

/**
 * Told of every change in the value of stock held, synchronously and inside the inventory
 * transaction, so a failure rolls the stock change back too (accounting values stock from it).
 */
public interface StockValueListener {

	void onStockValue(StockValueEvent event);
}
