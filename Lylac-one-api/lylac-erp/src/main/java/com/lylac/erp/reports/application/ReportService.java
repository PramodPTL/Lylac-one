package com.lylac.erp.reports.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.accounting.application.LedgerService;
import com.lylac.erp.accounting.domain.PostingRoles;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.entitlement.application.EntitlementService;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.payments.application.PaymentService;
import com.lylac.erp.purchasing.application.SupplierService;
import com.lylac.erp.purchasing.domain.Supplier;
import com.lylac.erp.reports.application.Report.Check;
import com.lylac.erp.reports.application.Report.Column;
import com.lylac.erp.reports.infrastructure.ReportQuery;
import com.lylac.erp.sales.application.CustomerService;

/**
 * Operational reports (plan V10.1) for the context's branch, or the business for outstanding
 * balances. Where a report's total has a counterpart in the books or the stock ledger, the report
 * carries that check, and the tests require it to match.
 */
@Service
public class ReportService {

	public static final int MAX_DAYS = 366;

	/** Report key, its title, the permission and plan feature it needs, and whether it takes a date range. */
	public record Definition(String key, String title, String permission, String feature, boolean dated) {
	}

	public static final List<Definition> DEFINITIONS = List.of(
			new Definition("SALES_BY_DAY", "Sales by day", ErpPermissions.SALES_VIEW, ErpFeatures.SALES, true),
			new Definition("SALES_BY_PRODUCT", "Sales by product", ErpPermissions.SALES_VIEW, ErpFeatures.SALES, true),
			new Definition("PURCHASES_BY_SUPPLIER", "Purchases by supplier", ErpPermissions.PURCHASING_VIEW, ErpFeatures.PURCHASING, true),
			new Definition("CURRENT_STOCK", "Current stock", ErpPermissions.INVENTORY_VIEW, ErpFeatures.INVENTORY, false),
			new Definition("LOW_STOCK", "Low stock", ErpPermissions.INVENTORY_VIEW, ErpFeatures.INVENTORY, false),
			new Definition("STOCK_VALUATION", "Stock valuation", ErpPermissions.INVENTORY_VIEW, ErpFeatures.INVENTORY, false),
			new Definition("CUSTOMER_OUTSTANDING", "Customer outstanding", ErpPermissions.PAYMENTS_VIEW, ErpFeatures.PAYMENTS, false),
			new Definition("SUPPLIER_OUTSTANDING", "Supplier outstanding", ErpPermissions.PAYMENTS_VIEW, ErpFeatures.PAYMENTS, false));

	private final ReportQuery query;
	private final LedgerService ledger;
	private final PaymentService payments;
	private final CustomerService customers;
	private final SupplierService suppliers;

	private final EntitlementService entitlements;

	public ReportService(ReportQuery query, LedgerService ledger, PaymentService payments, CustomerService customers,
			SupplierService suppliers, EntitlementService entitlements) {
		this.entitlements = entitlements;
		this.query = query;
		this.ledger = ledger;
		this.payments = payments;
		this.customers = customers;
		this.suppliers = suppliers;
	}

	public static Definition definition(String key) {
		return DEFINITIONS.stream().filter(d -> d.key().equalsIgnoreCase(key == null ? "" : key)).findFirst()
				.orElseThrow(() -> ErpException.notFound("Report"));
	}

	/** Reports the context may run: its permissions decide (plan V10.4 and baseline RBAC). */
	public List<Definition> available() {
		ErpContext c = ErpContextHolder.current();
		Set<String> features = entitlements.features(c.businessId());
		return DEFINITIONS.stream().filter(d -> c.has(d.permission()) && features.contains(d.feature())).toList();
	}

	@Transactional(readOnly = true)
	public Report run(String key, LocalDate from, LocalDate to) {
		ErpContext c = ErpContextHolder.current();
		Definition d = definition(key);
		if (!c.has(d.permission())) {
			throw ErpException.forbidden("You may not run the " + d.title().toLowerCase() + " report");
		}
		if (!entitlements.features(c.businessId()).contains(d.feature())) {
			throw ErpException.featureDisabled(d.feature());
		}
		LocalDate end = to == null ? LocalDate.now() : to;
		LocalDate start = from == null ? end.withDayOfMonth(1) : from;
		if (d.dated() && (start.isAfter(end) || start.plusDays(MAX_DAYS).isBefore(end))) {
			throw ErpException.invalid("A report covers 1 to " + MAX_DAYS + " days, from on or before to");
		}
		Integer b = c.branchId();
		Integer biz = c.businessId();
		return switch (d.key()) {
		case "SALES_BY_DAY" -> salesByDay(d, biz, b, start, end);
		case "SALES_BY_PRODUCT" -> salesByProduct(d, biz, b, start, end);
		case "PURCHASES_BY_SUPPLIER" -> purchases(d, biz, b, start, end);
		case "CURRENT_STOCK" -> stock(d, biz, b);
		case "LOW_STOCK" -> report(d, b, null, null, List.of(text("sku", "SKU"), text("name", "Product"),
				text("unit", "Unit"), number("reorder_level", "Reorder level"), number("available", "Available"), number("shortfall", "Short by")),
				query.lowStock(biz, b), List.of(), List.of());
		case "STOCK_VALUATION" -> valuation(d, biz, b);
		case "CUSTOMER_OUTSTANDING" -> outstanding(d, biz, CustomerService.PARTY);
		default -> outstanding(d, biz, SupplierService.PARTY);
		};
	}

	private Report salesByDay(Definition d, Integer biz, Integer b, LocalDate from, LocalDate to) {
		List<Map<String, Object>> rows = query.salesByDay(biz, b, from, to);
		BigDecimal taxable = sum(rows, "taxable").subtract(sum(rows, "return_taxable"));
		BigDecimal[] sales = ledger.roleMovement(biz, PostingRoles.SALES, from, to, b);
		BigDecimal[] returns = ledger.roleMovement(biz, PostingRoles.SALES_RETURNS, from, to, b);
		BigDecimal books = sales[1].subtract(sales[0]).subtract(returns[0].subtract(returns[1]));
		return report(d, b, from, to, List.of(date("day", "Date"), number("invoices", "Invoices"), money("taxable", "Taxable"),
				money("tax", "GST"), money("total", "Billed"), number("returns", "Returns"),
				money("return_taxable", "Returned taxable"), money("return_total", "Credited"), money("net", "Net")),
				rows, List.of("invoices", "taxable", "tax", "total", "returns", "return_taxable", "return_total", "net"),
				List.of(check("Net taxable sales against the sales and sales returns accounts", taxable, books)));
	}

	private Report salesByProduct(Definition d, Integer biz, Integer b, LocalDate from, LocalDate to) {
		List<Map<String, Object>> rows = query.salesByProduct(biz, b, from, to);
		BigDecimal[] sales = ledger.roleMovement(biz, PostingRoles.SALES, from, to, b);
		BigDecimal[] returns = ledger.roleMovement(biz, PostingRoles.SALES_RETURNS, from, to, b);
		BigDecimal books = sales[1].subtract(sales[0]).subtract(returns[0].subtract(returns[1]));
		BigDecimal[] cogs = ledger.roleMovement(biz, PostingRoles.COGS, from, to, b);
		// quantities are per product, in its unit: a total would add tablets to bottles (units plan, phase 4)
		return report(d, b, from, to, List.of(text("sku", "SKU"), text("name", "Product"), text("unit", "Unit"),
				number("sold", "Sold"), number("returned", "Returned"), money("net_taxable", "Net sales"),
				money("tax", "GST"), money("cost", "Cost of goods"), money("margin", "Gross margin")), rows,
				List.of("net_taxable", "tax", "cost", "margin"),
				List.of(check("Net sales against the sales and sales returns accounts", sum(rows, "net_taxable"), books),
						check("Cost of goods against the cost of goods sold account", sum(rows, "cost"),
								cogs[0].subtract(cogs[1]))));
	}

	private Report purchases(Definition d, Integer biz, Integer b, LocalDate from, LocalDate to) {
		List<Map<String, Object>> rows = query.purchasesBySupplier(biz, b, from, to);
		return report(d, b, from, to, List.of(text("name", "Supplier"), text("gstin", "GSTIN"), number("bills", "Bills"),
				money("taxable", "Taxable"), money("tax", "GST"), money("total", "Billed"), money("returned", "Returned"),
				money("net", "Net")), rows, List.of("bills", "taxable", "tax", "total", "returned", "net"), List.of());
	}

	private Report stock(Definition d, Integer biz, Integer b) {
		List<Map<String, Object>> rows = query.currentStock(biz, b);
		return report(d, b, null, null, List.of(text("sku", "SKU"), text("name", "Product"), text("unit", "Unit"),
				number("on_hand", "On hand"), number("reserved", "Reserved"), number("available", "Available"),
				number("quarantined", "Quarantined"), number("batches", "Batches"), date("nearest_expiry", "Nearest expiry"),
				money("value", "Value at cost")),
				rows, List.of("batches", "value"), List.of(stockCheck(biz, b, sum(rows, "value"))));
	}

	private Report valuation(Definition d, Integer biz, Integer b) {
		List<Map<String, Object>> rows = query.valuation(biz, b);
		return report(d, b, null, null, List.of(text("sku", "SKU"), text("name", "Product"), text("batch_no", "Batch"),
				date("expiry_date", "Expiry"), text("status", "Status"), text("unit", "Unit"), number("held", "Held"),
				money("unit_cost", "Unit cost"), money("value", "Value")), rows, List.of("value"),
				List.of(stockCheck(biz, b, sum(rows, "value"))));
	}

	private Check stockCheck(Integer biz, Integer b, BigDecimal value) {
		BigDecimal[] stock = ledger.roleMovement(biz, PostingRoles.STOCK, LocalDate.of(2000, 1, 1), LocalDate.of(9999, 12, 31), b);
		return check("Stock at cost against the stock account of this branch", value, stock[0].subtract(stock[1]));
	}

	private Report outstanding(Definition d, Integer biz, String party) {
		boolean customer = CustomerService.PARTY.equals(party);
		Map<Long, BigDecimal> balances = customer ? customers.balances(biz) : suppliers.balances(biz);
		Map<Long, PaymentService.PartyAgeing> ageing = new HashMap<>();
		for (PaymentService.PartyAgeing a : payments.ageing(party, LocalDate.now())) {
			ageing.put(a.partyId(), a);
		}
		Map<Long, String> names = new HashMap<>();
		if (customer) {
			for (Long id : balances.keySet()) {
				names.put(id, customers.get(biz, id).getName());
			}
		} else {
			for (Supplier s : suppliers.list(biz)) {
				names.put(s.getId(), s.getName());
			}
		}
		List<Map<String, Object>> rows = new ArrayList<>();
		for (Map.Entry<Long, BigDecimal> e : balances.entrySet()) {
			if (e.getValue().signum() == 0) {
				continue;
			}
			PaymentService.PartyAgeing a = ageing.get(e.getKey());
			Map<String, Object> r = new LinkedHashMap<>();
			r.put("party_id", e.getKey());
			r.put("name", names.getOrDefault(e.getKey(), String.valueOf(e.getKey())));
			r.put("not_due", a == null ? BigDecimal.ZERO : a.notDue());
			r.put("days_1_30", a == null ? BigDecimal.ZERO : a.days1to30());
			r.put("days_31_60", a == null ? BigDecimal.ZERO : a.days31to60());
			r.put("days_61_90", a == null ? BigDecimal.ZERO : a.days61to90());
			r.put("over_90", a == null ? BigDecimal.ZERO : a.over90());
			BigDecimal onBills = a == null ? BigDecimal.ZERO : a.total();
			r.put("not_on_bills", e.getValue().subtract(onBills));
			r.put("balance", e.getValue());
			rows.add(r);
		}
		rows.sort((x, y) -> ((BigDecimal) y.get("balance")).compareTo((BigDecimal) x.get("balance")));
		String role = customer ? PostingRoles.RECEIVABLE : PostingRoles.PAYABLE;
		BigDecimal[] m = ledger.roleMovement(biz, role, LocalDate.of(2000, 1, 1), LocalDate.of(9999, 12, 31), null);
		BigDecimal books = customer ? m[0].subtract(m[1]) : m[1].subtract(m[0]);
		return report(d, null, null, null, List.of(text("name", customer ? "Customer" : "Supplier"),
				money("not_due", "Not yet due"), money("days_1_30", "1-30 days late"), money("days_31_60", "31-60"),
				money("days_61_90", "61-90"), money("over_90", "Over 90"),
				money("not_on_bills", "Opening balance and advances"), money("balance", customer ? "Owes you" : "You owe")),
				rows, List.of("not_due", "days_1_30", "days_31_60", "days_61_90", "over_90", "not_on_bills", "balance"),
				List.of(check(customer ? "Total owed against the receivables account" : "Total owed against the payables account",
						sum(rows, "balance"), books)));
	}

	// ---------------------------------------------------------------- building

	private static Report report(Definition d, Integer branchId, LocalDate from, LocalDate to, List<Column> columns,
			List<Map<String, Object>> rows, List<String> totalled, List<Check> checks) {
		Map<String, Object> totals = new LinkedHashMap<>();
		for (String k : totalled) {
			totals.put(k, sum(rows, k));
		}
		return new Report(d.key(), d.title(), branchId, from, to, columns, rows, totals, checks);
	}

	private static Check check(String label, BigDecimal report, BigDecimal books) {
		BigDecimal r = report.setScale(2, java.math.RoundingMode.HALF_UP);
		BigDecimal b = books.setScale(2, java.math.RoundingMode.HALF_UP);
		return new Check(label, r, b, r.compareTo(b) == 0);
	}

	static BigDecimal sum(List<Map<String, Object>> rows, String key) {
		BigDecimal s = BigDecimal.ZERO;
		for (Map<String, Object> r : rows) {
			Object v = r.get(key);
			if (v != null) {
				s = s.add(v instanceof BigDecimal bd ? bd : new BigDecimal(v.toString()));
			}
		}
		return s;
	}

	private static Column text(String k, String l) {
		return new Column(k, l, "text");
	}

	private static Column number(String k, String l) {
		return new Column(k, l, "number");
	}

	private static Column money(String k, String l) {
		return new Column(k, l, "money");
	}

	private static Column date(String k, String l) {
		return new Column(k, l, "date");
	}
}
