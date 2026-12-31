package com.lylac.erp.accounting.domain;

/** Posting roles (plan V3.5): the names documents post to; each book maps them to its own accounts. */
public final class PostingRoles {

	public static final String CASH = "CASH";
	public static final String BANK = "BANK";
	public static final String CARD_UPI_CLEARING = "CARD_UPI_CLEARING";
	public static final String RECEIVABLE = "RECEIVABLE";
	public static final String STOCK = "STOCK";
	/** Stock sent to another branch and not yet received there (GST fix plan R4). */
	public static final String STOCK_IN_TRANSIT = "STOCK_IN_TRANSIT";
	public static final String INPUT_CGST = "INPUT_CGST";
	public static final String INPUT_SGST = "INPUT_SGST";
	public static final String INPUT_IGST = "INPUT_IGST";
	public static final String SUPPLIER_ADVANCE = "SUPPLIER_ADVANCE";
	public static final String PAYABLE = "PAYABLE";
	public static final String OUTPUT_CGST = "OUTPUT_CGST";
	public static final String OUTPUT_SGST = "OUTPUT_SGST";
	public static final String OUTPUT_IGST = "OUTPUT_IGST";
	public static final String COMPOSITION_TAX_PAYABLE = "COMPOSITION_TAX_PAYABLE";
	public static final String CUSTOMER_ADVANCE = "CUSTOMER_ADVANCE";
	public static final String EXPENSES_PAYABLE = "EXPENSES_PAYABLE";
	public static final String CAPITAL = "CAPITAL";
	public static final String RETAINED_EARNINGS = "RETAINED_EARNINGS";
	public static final String OPENING_BALANCE = "OPENING_BALANCE";
	public static final String SALES = "SALES";
	public static final String SALES_RETURNS = "SALES_RETURNS";
	public static final String DISCOUNT_RECEIVED = "DISCOUNT_RECEIVED";
	public static final String OTHER_INCOME = "OTHER_INCOME";
	public static final String ROUND_OFF = "ROUND_OFF";
	public static final String COGS = "COGS";
	public static final String STOCK_WRITE_OFF = "STOCK_WRITE_OFF";
	public static final String STOCK_ADJUSTMENT = "STOCK_ADJUSTMENT";
	public static final String DISCOUNT_ALLOWED = "DISCOUNT_ALLOWED";
	public static final String CASH_OVER_SHORT = "CASH_OVER_SHORT";
	public static final String GATEWAY_CHARGES = "GATEWAY_CHARGES";
	public static final String COMPOSITION_TAX = "COMPOSITION_TAX";
	public static final String GENERAL_EXPENSE = "GENERAL_EXPENSE";

	private PostingRoles() {
	}
}
