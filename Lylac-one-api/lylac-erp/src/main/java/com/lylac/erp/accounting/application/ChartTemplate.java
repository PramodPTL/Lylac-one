package com.lylac.erp.accounting.application;

import java.util.ArrayList;
import java.util.List;

import com.lylac.erp.accounting.domain.AccountType;
import com.lylac.erp.accounting.domain.PostingRoles;

/**
 * Standard chart of accounts for an Indian retail pharmacy (plan V3.2, decision D22): one template
 * for the regular GST scheme and one for the composition scheme, which cannot take input credit or
 * charge GST and instead pays composition tax as a cost. Owners can add and rename accounts. The
 * template needs an accountant's review before real use (decisions log, adviser column).
 */
public final class ChartTemplate {

	/** One template line: code, name, type, parent code (null for a top group), group flag, posting role. */
	public record Line(String code, String name, AccountType type, String parent, boolean group, String role) {
	}

	private ChartTemplate() {
	}

	/**
	 * Lylac-One's own chart (plan V11.1): a small company that sells software subscriptions. GST on
	 * subscription invoices (V11.2) is not built, so the chart has no GST accounts yet.
	 */
	public static List<Line> platform() {
		List<Line> l = new ArrayList<>();
		l.add(new Line("1000", "Assets", AccountType.ASSET, null, true, null));
		l.add(new Line("1100", "Cash in hand", AccountType.ASSET, "1000", false, PostingRoles.CASH));
		l.add(new Line("1110", "Bank account", AccountType.ASSET, "1000", false, PostingRoles.BANK));
		l.add(new Line("1200", "Receivable from pharmacies", AccountType.ASSET, "1000", false, PostingRoles.RECEIVABLE));
		l.add(new Line("1600", "Computer equipment", AccountType.ASSET, "1000", false, null));
		l.add(new Line("2000", "Liabilities", AccountType.LIABILITY, null, true, null));
		l.add(new Line("2100", "Payable to vendors", AccountType.LIABILITY, "2000", false, PostingRoles.PAYABLE));
		l.add(new Line("2400", "Expenses payable", AccountType.LIABILITY, "2000", false, PostingRoles.EXPENSES_PAYABLE));
		l.add(new Line("3000", "Equity", AccountType.EQUITY, null, true, null));
		l.add(new Line("3100", "Founders' capital", AccountType.EQUITY, "3000", false, PostingRoles.CAPITAL));
		l.add(new Line("3200", "Retained earnings", AccountType.EQUITY, "3000", false, PostingRoles.RETAINED_EARNINGS));
		l.add(new Line("3300", "Opening balances", AccountType.EQUITY, "3000", false, PostingRoles.OPENING_BALANCE));
		l.add(new Line("4000", "Income", AccountType.INCOME, null, true, null));
		l.add(new Line("4100", "Subscription income", AccountType.INCOME, "4000", false, null));
		l.add(new Line("4400", "Other income", AccountType.INCOME, "4000", false, PostingRoles.OTHER_INCOME));
		l.add(new Line("4500", "Rounding", AccountType.INCOME, "4000", false, PostingRoles.ROUND_OFF));
		l.add(new Line("5000", "Expenses", AccountType.EXPENSE, null, true, null));
		l.add(new Line("5400", "Hosting and infrastructure", AccountType.EXPENSE, "5000", false, null));
		l.add(new Line("5410", "Salaries", AccountType.EXPENSE, "5000", false, null));
		l.add(new Line("5420", "Software and services", AccountType.EXPENSE, "5000", false, null));
		l.add(new Line("5430", "Other expenses", AccountType.EXPENSE, "5000", false, PostingRoles.GENERAL_EXPENSE));
		l.add(new Line("5500", "Payment gateway charges", AccountType.EXPENSE, "5000", false, PostingRoles.GATEWAY_CHARGES));
		return l;
	}

	public static List<Line> forScheme(String gstScheme) {
		boolean composition = "COMPOSITION".equals(gstScheme);
		boolean registered = !"UNREGISTERED".equals(gstScheme);
		List<Line> l = new ArrayList<>();
		l.add(new Line("1000", "Assets", AccountType.ASSET, null, true, null));
		l.add(new Line("1100", "Cash in hand", AccountType.ASSET, "1000", false, PostingRoles.CASH));
		l.add(new Line("1110", "Bank account", AccountType.ASSET, "1000", false, PostingRoles.BANK));
		l.add(new Line("1120", "Card and UPI receipts to settle", AccountType.ASSET, "1000", false, PostingRoles.CARD_UPI_CLEARING));
		l.add(new Line("1200", "Trade receivables", AccountType.ASSET, "1000", false, PostingRoles.RECEIVABLE));
		l.add(new Line("1300", "Stock in trade", AccountType.ASSET, "1000", false, PostingRoles.STOCK));
		l.add(new Line("1310", "Stock in transit between branches", AccountType.ASSET, "1000", false,
				PostingRoles.STOCK_IN_TRANSIT));
		if (registered && !composition) {
			l.add(new Line("1400", "Input CGST", AccountType.ASSET, "1000", false, PostingRoles.INPUT_CGST));
			l.add(new Line("1410", "Input SGST", AccountType.ASSET, "1000", false, PostingRoles.INPUT_SGST));
			l.add(new Line("1420", "Input IGST", AccountType.ASSET, "1000", false, PostingRoles.INPUT_IGST));
		}
		l.add(new Line("1500", "Advances to suppliers", AccountType.ASSET, "1000", false, PostingRoles.SUPPLIER_ADVANCE));

		l.add(new Line("2000", "Liabilities", AccountType.LIABILITY, null, true, null));
		l.add(new Line("2100", "Trade payables", AccountType.LIABILITY, "2000", false, PostingRoles.PAYABLE));
		if (registered && !composition) {
			l.add(new Line("2200", "Output CGST", AccountType.LIABILITY, "2000", false, PostingRoles.OUTPUT_CGST));
			l.add(new Line("2210", "Output SGST", AccountType.LIABILITY, "2000", false, PostingRoles.OUTPUT_SGST));
			l.add(new Line("2220", "Output IGST", AccountType.LIABILITY, "2000", false, PostingRoles.OUTPUT_IGST));
		}
		if (composition) {
			l.add(new Line("2230", "Composition tax payable", AccountType.LIABILITY, "2000", false,
					PostingRoles.COMPOSITION_TAX_PAYABLE));
		}
		l.add(new Line("2300", "Customer advances", AccountType.LIABILITY, "2000", false, PostingRoles.CUSTOMER_ADVANCE));
		l.add(new Line("2400", "Expenses payable", AccountType.LIABILITY, "2000", false, PostingRoles.EXPENSES_PAYABLE));

		l.add(new Line("3000", "Equity", AccountType.EQUITY, null, true, null));
		l.add(new Line("3100", "Owner's capital", AccountType.EQUITY, "3000", false, PostingRoles.CAPITAL));
		l.add(new Line("3200", "Retained earnings", AccountType.EQUITY, "3000", false, PostingRoles.RETAINED_EARNINGS));
		l.add(new Line("3300", "Opening balances", AccountType.EQUITY, "3000", false, PostingRoles.OPENING_BALANCE));

		l.add(new Line("4000", "Income", AccountType.INCOME, null, true, null));
		l.add(new Line("4100", "Sales", AccountType.INCOME, "4000", false, PostingRoles.SALES));
		l.add(new Line("4200", "Sales returns", AccountType.INCOME, "4000", false, PostingRoles.SALES_RETURNS));
		l.add(new Line("4300", "Discount received", AccountType.INCOME, "4000", false, PostingRoles.DISCOUNT_RECEIVED));
		l.add(new Line("4400", "Other income", AccountType.INCOME, "4000", false, PostingRoles.OTHER_INCOME));
		l.add(new Line("4500", "Rounding", AccountType.INCOME, "4000", false, PostingRoles.ROUND_OFF));

		l.add(new Line("5000", "Expenses", AccountType.EXPENSE, null, true, null));
		l.add(new Line("5100", "Cost of goods sold", AccountType.EXPENSE, "5000", false, PostingRoles.COGS));
		l.add(new Line("5200", "Expired and damaged stock", AccountType.EXPENSE, "5000", false, PostingRoles.STOCK_WRITE_OFF));
		l.add(new Line("5210", "Stock count differences", AccountType.EXPENSE, "5000", false, PostingRoles.STOCK_ADJUSTMENT));
		l.add(new Line("5300", "Discount allowed", AccountType.EXPENSE, "5000", false, PostingRoles.DISCOUNT_ALLOWED));
		l.add(new Line("5310", "Cash shortage and excess", AccountType.EXPENSE, "5000", false, PostingRoles.CASH_OVER_SHORT));
		l.add(new Line("5400", "Rent", AccountType.EXPENSE, "5000", false, null));
		l.add(new Line("5410", "Salaries and wages", AccountType.EXPENSE, "5000", false, null));
		l.add(new Line("5420", "Electricity", AccountType.EXPENSE, "5000", false, null));
		l.add(new Line("5430", "Other expenses", AccountType.EXPENSE, "5000", false, PostingRoles.GENERAL_EXPENSE));
		l.add(new Line("5500", "Payment gateway charges", AccountType.EXPENSE, "5000", false, PostingRoles.GATEWAY_CHARGES));
		if (composition) {
			l.add(new Line("5600", "Composition tax", AccountType.EXPENSE, "5000", false, PostingRoles.COMPOSITION_TAX));
		}
		return l;
	}
}
