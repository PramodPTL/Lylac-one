package com.lylac.erp.gst.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read side of GST reporting (plan V8.3): the tax lines of sales (with their delivery charges), credit notes,
 * purchases, purchase returns, expenses, expiry credit notes and input tax credit reversals for a period, read straight
 * from their tables. Every query takes the business id; the branch and the GST registration (GST fix plan R3: a
 * return is for one GSTIN) are optional.
 */
@Repository
public class GstReportQuery {

	/**
	 * One tax line of a document, with the counterparty it was with. {@code originalTotal}: for a credit note, the
	 * total of the invoice it is against; {@code itcStatus}: for a purchase, its input tax credit status; {@code unit}:
	 * the base unit its quantity counts (units plan, phase 6): a sale's own, saved on the invoice line, and a credit
	 * note's from the invoice line it returns; null when not recorded, and for a charge.
	 */
	public record TaxLine(String kind, Long documentId, String number, LocalDate date, String partyName, String partyGstin,
			String placeOfSupply, String hsnCode, BigDecimal rate, String category, int quantity, BigDecimal taxable,
			BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess, String reference, BigDecimal originalTotal,
			String itcStatus, String unit) {
	}

	/** Who and when a report covers. {@code branchId} and {@code registrationId} are optional. */
	public record Scope(Integer businessId, LocalDate from, LocalDate to, Integer branchId, Long registrationId) {
	}

	private final NamedParameterJdbcTemplate jdbc;

	public GstReportQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<TaxLine> sales(Scope s) {
		return jdbc.query("select i.id, i.number, i.invoice_date, c.name, c.gstin, i.place_of_supply, l.hsn_code, l.gst_rate, "
				+ "l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.grand_total::text, "
				+ "i.grand_total, null, l.base_unit "
				+ "from lylac_erp.erp_sales_invoice_line l join lylac_erp.erp_sales_invoice i on i.id = l.invoice_id "
				+ "join lylac_erp.erp_customer_account c on c.id = i.customer_account_id "
				+ "where l.business_id = :business and i.business_id = :business and c.business_id = :business "
				+ "and i.invoice_date between :from and :to and i.journal_entry_id is not null " + scope("i")
				// GST fix plan S4: the delivery charge is an outward supply with its own tax
				+ "union all select i.id, i.number, i.invoice_date, c.name, c.gstin, i.place_of_supply, ch.hsn_code, "
				+ "ch.gst_rate, ch.tax_category, 0, ch.taxable_value, ch.cgst, ch.sgst, ch.igst, ch.cess, i.grand_total::text, "
				+ "i.grand_total, null, null "
				+ "from lylac_erp.erp_sales_invoice_charge ch join lylac_erp.erp_sales_invoice i on i.id = ch.invoice_id "
				+ "join lylac_erp.erp_customer_account c on c.id = i.customer_account_id "
				+ "where ch.business_id = :business and i.business_id = :business and c.business_id = :business "
				+ "and i.invoice_date between :from and :to and i.journal_entry_id is not null " + scope("i")
				+ "order by 3, 1", params(s), (rs, n) -> line("SALE", rs));
	}

	public List<TaxLine> salesReturns(Scope s) {
		return jdbc.query("select r.id, r.number, r.return_date, c.name, c.gstin, i.place_of_supply, l.hsn_code, l.gst_rate, "
				+ "l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.number, i.grand_total, null, "
				+ "il.base_unit "
				+ "from lylac_erp.erp_sales_return_line l join lylac_erp.erp_sales_return r on r.id = l.return_id "
				+ "join lylac_erp.erp_sales_invoice i on i.id = r.invoice_id "
				+ "left join lylac_erp.erp_sales_invoice_line il on il.id = l.invoice_line_id and il.business_id = :business "
				+ "join lylac_erp.erp_customer_account c on c.id = r.customer_account_id "
				+ "where l.business_id = :business and r.business_id = :business and i.business_id = :business "
				+ "and c.business_id = :business and r.return_date between :from and :to and r.journal_entry_id is not null "
				+ scope("r")
				+ "union all select r.id, r.number, r.return_date, c.name, c.gstin, i.place_of_supply, rc.hsn_code, rc.gst_rate, "
				+ "rc.tax_category, 0, rc.taxable_value, rc.cgst, rc.sgst, rc.igst, rc.cess, i.number, i.grand_total, null, null "
				+ "from lylac_erp.erp_sales_return_charge rc join lylac_erp.erp_sales_return r on r.id = rc.return_id "
				+ "join lylac_erp.erp_sales_invoice i on i.id = r.invoice_id "
				+ "join lylac_erp.erp_customer_account c on c.id = r.customer_account_id "
				+ "where rc.business_id = :business and r.business_id = :business and i.business_id = :business "
				+ "and c.business_id = :business and r.return_date between :from and :to and r.journal_entry_id is not null "
				+ scope("r") + "order by 3, 1", params(s), (rs, n) -> line("CREDIT_NOTE", rs));
	}

	public List<TaxLine> purchases(Scope s) {
		return jdbc.query("select i.id, i.supplier_invoice_no, i.invoice_date, su.name, su.gstin, su.state_code, l.hsn_code, "
				+ "l.gst_rate, l.tax_category, l.quantity + l.free_quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, "
				+ "i.number, null, i.itc_status, null "
				+ "from lylac_erp.erp_purchase_invoice_line l join lylac_erp.erp_purchase_invoice i on i.id = l.invoice_id "
				+ "join lylac_erp.erp_supplier su on su.id = i.supplier_id "
				+ "where l.business_id = :business and i.business_id = :business and su.business_id = :business "
				+ "and i.status = 'RECEIVED' and i.invoice_date between :from and :to " + scope("i")
				+ "order by i.invoice_date, i.id, l.line_no", params(s), (rs, n) -> line("PURCHASE", rs));
	}

	public List<TaxLine> purchaseReturns(Scope s) {
		return jdbc.query("select r.id, r.number, r.return_date, su.name, su.gstin, su.state_code, l.hsn_code, l.gst_rate, "
				+ "l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, i.supplier_invoice_no, null, "
				+ "i.itc_status, null "
				+ "from lylac_erp.erp_purchase_return_line l join lylac_erp.erp_purchase_return r on r.id = l.return_id "
				+ "join lylac_erp.erp_purchase_invoice i on i.id = r.invoice_id "
				+ "join lylac_erp.erp_supplier su on su.id = r.supplier_id "
				+ "where l.business_id = :business and r.business_id = :business and i.business_id = :business "
				+ "and su.business_id = :business and r.return_date between :from and :to " + scope("r")
				+ "order by r.return_date, r.id, l.id", params(s), (rs, n) -> line("DEBIT_NOTE", rs));
	}

	/** Expenses whose GST was claimed as input tax. */
	public List<TaxLine> expenses(Scope s) {
		return jdbc.query("select e.id, e.number, e.expense_date, e.payee, e.supplier_gstin, e.supplier_state, null, e.gst_rate, "
				+ "'TAXABLE', 1, e.taxable_amount, e.cgst, e.sgst, e.igst, 0::numeric, e.number, null, null, null "
				+ "from lylac_erp.erp_expense e where e.business_id = :business and e.gst_claimed and e.journal_entry_id is not null "
				+ "and e.expense_date between :from and :to " + scope("e") + "order by e.expense_date, e.id",
				params(s), (rs, n) -> line("EXPENSE", rs));
	}

	/** Supplier credit notes for expired stock, with the input tax they reverse (by the supplier's state). */
	public List<TaxLine> expiryCredits(Scope s) {
		return jdbc.query("select r.id, r.credit_note_no, r.credit_date, su.name, su.gstin, su.state_code, null, 0::numeric, "
				+ "'TAXABLE', 0, r.credit_taxable, r.credit_tax, 0::numeric, 0::numeric, 0::numeric, r.number, null, null, null "
				+ "from lylac_erp.erp_expiry_return r join lylac_erp.erp_supplier su on su.id = r.supplier_id "
				+ "where r.business_id = :business and su.business_id = :business and r.status = 'CREDITED' "
				+ "and r.credit_date between :from and :to " + scope("r") + "order by r.credit_date, r.id",
				params(s), (rs, n) -> line("SUPPLIER_CREDIT", rs));
	}

	/** Input tax credit given back on written-off stock and refused expiry returns (GST fix plan E1, E2). */
	public List<TaxLine> itcReversals(Scope s) {
		return jdbc.query("select r.id, r.reason, r.reversal_date, null, null, null, null, 0::numeric, 'TAXABLE', r.units, "
				+ "0::numeric, r.cgst, r.sgst, r.igst, r.cess, r.source_key, null, null, null "
				+ "from lylac_erp.erp_itc_reversal r where r.business_id = :business "
				+ "and r.reversal_date between :from and :to " + scope("r") + "order by r.reversal_date, r.id",
				params(s), (rs, n) -> line("ITC_REVERSAL", rs));
	}

	/**
	 * Tax invoices for stock sent to another GSTIN of the business (GST fix plan R4): outward supplies of the sending
	 * GSTIN to the receiving one.
	 */
	public List<TaxLine> transfersOut(Scope s) {
		return jdbc.query("select t.id, t.number, t.transfer_date, 'Own branch, other GSTIN', t.to_gstin, t.place_of_supply, "
				+ "l.hsn_code, l.gst_rate, l.tax_category, l.quantity, l.taxable_value, l.cgst, l.sgst, l.igst, l.cess, "
				+ "t.grand_total::text, t.grand_total, null, pp.base_unit "
				+ "from lylac_erp.erp_stock_transfer_line l join lylac_erp.erp_stock_transfer t on t.id = l.transfer_id "
				+ "left join lylac_erp.erp_product_profile pp on pp.product_id = l.product_id and pp.business_id = :business "
				+ "where l.business_id = :business and t.business_id = :business and t.kind = 'TAX_INVOICE' "
				+ "and t.transfer_date between :from and :to "
				+ "and (cast(:branch as integer) is null or t.from_branch_id = cast(:branch as integer)) "
				+ "and (cast(:registration as bigint) is null or t.from_registration_id = cast(:registration as bigint)) "
				+ "order by t.transfer_date, t.id, l.line_no", params(s), (rs, n) -> line("TRANSFER_OUT", rs));
	}

	/** Stock received from another GSTIN of the business, with the input tax credit it carries (GST fix plan R4). */
	public List<TaxLine> transfersIn(Scope s) {
		return jdbc.query("select t.id, t.number, t.transfer_date, 'Own branch, other GSTIN', t.from_gstin, "
				+ "substring(t.from_gstin from 1 for 2), l.hsn_code, l.gst_rate, l.tax_category, l.quantity, l.taxable_value, "
				+ "l.cgst, l.sgst, l.igst, l.cess, t.number, null, t.itc_status, null "
				+ "from lylac_erp.erp_stock_transfer_line l join lylac_erp.erp_stock_transfer t on t.id = l.transfer_id "
				+ "where l.business_id = :business and t.business_id = :business and t.kind = 'TAX_INVOICE' "
				+ "and t.status = 'RECEIVED' and t.received_date between :from and :to "
				+ "and (cast(:branch as integer) is null or t.to_branch_id = cast(:branch as integer)) "
				+ "and (cast(:registration as bigint) is null or t.to_registration_id = cast(:registration as bigint)) "
				+ "order by t.received_date, t.id, l.line_no", params(s), (rs, n) -> line("TRANSFER_IN", rs));
	}

	/** The numbers of the invoices and credit notes issued in the period, for the documents-issued table. */
	public List<String[]> issuedNumbers(Scope s) {
		return jdbc.query("select 'INVOICE', i.number from lylac_erp.erp_sales_invoice i where i.business_id = :business "
				+ "and i.invoice_date between :from and :to and i.journal_entry_id is not null " + scope("i")
				+ "union all select 'CREDIT_NOTE', r.number from lylac_erp.erp_sales_return r where r.business_id = :business "
				+ "and r.return_date between :from and :to and r.journal_entry_id is not null " + scope("r")
				// stock sent to another branch: a tax invoice between GSTINs, else a delivery challan (GST fix plan R4)
				+ "union all select case when t.kind = 'TAX_INVOICE' then 'INVOICE' else 'CHALLAN' end, t.number "
				+ "from lylac_erp.erp_stock_transfer t where t.business_id = :business "
				+ "and t.transfer_date between :from and :to "
				+ "and (cast(:branch as integer) is null or t.from_branch_id = cast(:branch as integer)) "
				+ "and (cast(:registration as bigint) is null or t.from_registration_id = cast(:registration as bigint)) "
				+ "order by 1, 2",
				params(s), (rs, n) -> new String[] { rs.getString(1), rs.getString(2) });
	}

	/** GST documents of the period that carry no registration, so no return includes them. */
	public long unassigned(Integer businessId, LocalDate from, LocalDate to) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("business", businessId).addValue("from", from)
				.addValue("to", to);
		Long n = jdbc.queryForObject("select (select count(*) from lylac_erp.erp_sales_invoice where business_id = :business "
				+ "and registration_id is null and journal_entry_id is not null and invoice_date between :from and :to) "
				+ "+ (select count(*) from lylac_erp.erp_sales_return where business_id = :business and registration_id is null "
				+ "and journal_entry_id is not null and return_date between :from and :to) "
				+ "+ (select count(*) from lylac_erp.erp_purchase_invoice where business_id = :business "
				+ "and registration_id is null and status = 'RECEIVED' and tax_total <> 0 and invoice_date between :from and :to) "
				+ "+ (select count(*) from lylac_erp.erp_expense where business_id = :business and registration_id is null "
				+ "and gst_claimed and journal_entry_id is not null and expense_date between :from and :to)", p, Long.class);
		return n == null ? 0 : n;
	}

	private static String scope(String alias) {
		return "and (cast(:branch as integer) is null or " + alias + ".branch_id = cast(:branch as integer)) "
				+ "and (cast(:registration as bigint) is null or " + alias + ".registration_id = cast(:registration as bigint)) ";
	}

	private static TaxLine line(String kind, java.sql.ResultSet rs) throws java.sql.SQLException {
		return new TaxLine(kind, rs.getLong(1), rs.getString(2), rs.getObject(3, LocalDate.class), rs.getString(4),
				rs.getString(5), rs.getString(6), rs.getString(7), rs.getBigDecimal(8), rs.getString(9), rs.getInt(10),
				rs.getBigDecimal(11), rs.getBigDecimal(12), rs.getBigDecimal(13), rs.getBigDecimal(14), rs.getBigDecimal(15),
				rs.getString(16), rs.getBigDecimal(17), rs.getString(18), rs.getString(19));
	}

	private static MapSqlParameterSource params(Scope s) {
		return new MapSqlParameterSource().addValue("business", s.businessId()).addValue("from", s.from())
				.addValue("to", s.to()).addValue("branch", s.branchId()).addValue("registration", s.registrationId());
	}
}
