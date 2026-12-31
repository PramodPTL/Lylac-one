package com.lylac.erp.gst.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read side of GST reporting (plan V8.3): the tax lines of sales, credit notes, purchases, purchase
 * returns, expenses and expiry credit notes for a period, read straight from their tables. Every query
 * takes the business id; the branch is optional.
 */
@Repository
public class GstReportQuery {

	/**
	 * One tax line of a document, with the counterparty it was with. {@code unit} is the base unit its quantity counts
	 * (units plan, phase 6): a sale's own, a credit note's from the invoice line it returns; null when not recorded.
	 */
	public record TaxLine(String kind, Long documentId, String number, LocalDate date, String partyName, String partyGstin,
			String placeOfSupply, String hsnCode, BigDecimal rate, String category, int quantity, BigDecimal taxable,
			BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess, String reference, String unit) {
	}

	private final NamedParameterJdbcTemplate jdbc;

	public GstReportQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<TaxLine> sales(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return jdbc.query("select i.id, i.number, i.invoice_date, c.name, c.gstin, i.place_of_supply, l.hsn_code, l.gst_rate, "
				+ "l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.grand_total::text, l.base_unit "
				+ "from lylac_erp.erp_sales_invoice_line l join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id "
				+ "join lylac_erp.erp_customer_account c on c.id = i.customer_account_id "
				+ "where l.business_id = :business and i.business_id = :business and c.business_id = :business "
				+ "and i.invoice_date between :from and :to and i.journal_entry_id is not null "
				+ "and (cast(:branch as integer) is null or i.branch_id = cast(:branch as integer)) "
				+ "order by i.invoice_date, i.id, l.line_no", params(businessId, from, to, branchId), (rs, n) -> line("SALE", rs));
	}

	public List<TaxLine> salesReturns(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return jdbc.query("select r.id, r.number, r.return_date, c.name, c.gstin, i.place_of_supply, l.hsn_code, l.gst_rate, "
				+ "l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.number, il.base_unit "
				+ "from lylac_erp.erp_sales_return_line l join lylac_erp.erp_sales_return r on r.id = l.return_id "
				+ "join lylac_erp.erp_sales_invoice i on i.id = r.invoice_id "
				+ "left join lylac_erp.erp_sales_invoice_line il on il.id = l.invoice_line_id and il.business_id = :business "
				+ "join lylac_erp.erp_customer_account c on c.id = r.customer_account_id "
				+ "where l.business_id = :business and r.business_id = :business and i.business_id = :business "
				+ "and c.business_id = :business and r.return_date between :from and :to and r.journal_entry_id is not null "
				+ "and (cast(:branch as integer) is null or r.branch_id = cast(:branch as integer)) "
				+ "order by r.return_date, r.id, l.id", params(businessId, from, to, branchId), (rs, n) -> line("CREDIT_NOTE", rs));
	}

	public List<TaxLine> purchases(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return jdbc.query("select i.id, i.supplier_invoice_no, i.invoice_date, s.name, s.gstin, s.state_code, l.hsn_code, "
				+ "l.gst_rate, l.tax_category, l.quantity + l.free_quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.number "
				+ "from lylac_erp.erp_purchase_invoice_line l join lylac_erp.erp_purchase_invoice i on i.id = l.invoice_id "
				+ "join lylac_erp.erp_supplier s on s.id = i.supplier_id "
				+ "where l.business_id = :business and i.business_id = :business and s.business_id = :business "
				+ "and i.status = 'RECEIVED' and i.invoice_date between :from and :to "
				+ "and (cast(:branch as integer) is null or i.branch_id = cast(:branch as integer)) "
				+ "order by i.invoice_date, i.id, l.line_no", params(businessId, from, to, branchId), (rs, n) -> line("PURCHASE", rs));
	}

	public List<TaxLine> purchaseReturns(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return jdbc.query("select r.id, r.number, r.return_date, s.name, s.gstin, s.state_code, l.hsn_code, l.gst_rate, "
				+ "l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.supplier_invoice_no "
				+ "from lylac_erp.erp_purchase_return_line l join lylac_erp.erp_purchase_return r on r.id = l.return_id "
				+ "join lylac_erp.erp_purchase_invoice i on i.id = r.invoice_id join lylac_erp.erp_supplier s on s.id = r.supplier_id "
				+ "where l.business_id = :business and r.business_id = :business and i.business_id = :business "
				+ "and s.business_id = :business and r.return_date between :from and :to "
				+ "and (cast(:branch as integer) is null or r.branch_id = cast(:branch as integer)) "
				+ "order by r.return_date, r.id, l.id", params(businessId, from, to, branchId), (rs, n) -> line("DEBIT_NOTE", rs));
	}

	/** Expenses whose GST was claimed as input tax. */
	public List<TaxLine> expenses(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return jdbc.query("select e.id, e.number, e.expense_date, e.payee, e.supplier_gstin, e.supplier_state, null, e.gst_rate, "
				+ "'TAXABLE', 1, e.taxable_amount, e.cgst, e.sgst, e.igst, 0::numeric, e.number "
				+ "from lylac_erp.erp_expense e where e.business_id = :business and e.gst_claimed and e.journal_entry_id is not null "
				+ "and e.expense_date between :from and :to "
				+ "and (cast(:branch as integer) is null or e.branch_id = cast(:branch as integer)) order by e.expense_date, e.id",
				params(businessId, from, to, branchId), (rs, n) -> line("EXPENSE", rs));
	}

	/** Supplier credit notes for expired stock, with the input tax they reverse (by the supplier's state). */
	public List<TaxLine> expiryCredits(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return jdbc.query("select r.id, r.credit_note_no, r.credit_date, s.name, s.gstin, s.state_code, null, 0::numeric, "
				+ "'TAXABLE', 0, r.credit_taxable, r.credit_tax, 0::numeric, 0::numeric, 0::numeric, r.number "
				+ "from lylac_erp.erp_expiry_return r join lylac_erp.erp_supplier s on s.id = r.supplier_id "
				+ "where r.business_id = :business and s.business_id = :business and r.status = 'CREDITED' "
				+ "and r.credit_date between :from and :to "
				+ "and (cast(:branch as integer) is null or r.branch_id = cast(:branch as integer)) order by r.credit_date, r.id",
				params(businessId, from, to, branchId), (rs, n) -> line("SUPPLIER_CREDIT", rs));
	}

	private static TaxLine line(String kind, java.sql.ResultSet rs) throws java.sql.SQLException {
		return new TaxLine(kind, rs.getLong(1), rs.getString(2), rs.getObject(3, LocalDate.class), rs.getString(4),
				rs.getString(5), rs.getString(6), rs.getString(7), rs.getBigDecimal(8), rs.getString(9), rs.getInt(10),
				rs.getBigDecimal(11), rs.getBigDecimal(12), rs.getBigDecimal(13), rs.getBigDecimal(14), rs.getBigDecimal(15),
				rs.getString(16), rs.getMetaData().getColumnCount() >= 17 ? rs.getString(17) : null);
	}

	private static MapSqlParameterSource params(Integer businessId, LocalDate from, LocalDate to, Integer branchId) {
		return new MapSqlParameterSource().addValue("business", businessId).addValue("from", from).addValue("to", to)
				.addValue("branch", branchId);
	}
}
