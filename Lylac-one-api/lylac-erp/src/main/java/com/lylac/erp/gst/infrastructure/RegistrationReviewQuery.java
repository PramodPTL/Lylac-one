package com.lylac.erp.gst.infrastructure;

import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * GST fix plan phase 3 (moving existing data, step 4): issued documents and GST journal entries of a business
 * that have no GST registration, for review. Every query takes the business id.
 */
@Repository
public class RegistrationReviewQuery {

	public record Unlinked(String kind, Long id, String number, LocalDate date, Integer branchId) {
	}

	private final NamedParameterJdbcTemplate jdbc;

	public RegistrationReviewQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Issued GST documents without a registration, oldest first (at most 500). */
	public List<Unlinked> documents(Integer businessId) {
		return jdbc.query("select * from ("
				+ "select 'SALES_INVOICE' kind, id, number, invoice_date d, branch_id from lylac_erp.erp_sales_invoice "
				+ "where business_id = :business and registration_id is null and journal_entry_id is not null "
				+ "union all select 'CREDIT_NOTE', id, number, return_date, branch_id from lylac_erp.erp_sales_return "
				+ "where business_id = :business and registration_id is null and journal_entry_id is not null "
				+ "union all select 'PURCHASE_BILL', id, number, invoice_date, branch_id from lylac_erp.erp_purchase_invoice "
				+ "where business_id = :business and registration_id is null and status = 'RECEIVED' "
				+ "union all select 'DEBIT_NOTE', id, number, return_date, branch_id from lylac_erp.erp_purchase_return "
				+ "where business_id = :business and registration_id is null "
				+ "union all select 'EXPENSE', id, number, expense_date, branch_id from lylac_erp.erp_expense "
				+ "where business_id = :business and registration_id is null and gst_claimed "
				+ "union all select 'EXPIRY_RETURN', id, number, return_date, branch_id from lylac_erp.erp_expiry_return "
				+ "where business_id = :business and registration_id is null"
				+ ") u order by d, number limit 500", new MapSqlParameterSource("business", businessId),
				(rs, n) -> new Unlinked(rs.getString(1), rs.getLong(2), rs.getString(3), rs.getObject(4, LocalDate.class),
						rs.getInt(5)));
	}

	/** Journal entries with a line on an input or output GST account and no registration (at most 500). */
	public List<Unlinked> gstEntries(Integer businessId) {
		return jdbc.query("select 'JOURNAL_ENTRY', e.id, e.number, e.entry_date, e.branch_id "
				+ "from lylac_erp.erp_journal_entry e where e.business_id = :business and e.registration_id is null "
				+ "and exists (select 1 from lylac_erp.erp_journal_line l join lylac_erp.erp_posting_rule r "
				+ "on r.account_id = l.account_id and r.business_id = :business "
				+ "where l.entry_id = e.id and l.business_id = :business and r.role in "
				+ "('INPUT_CGST', 'INPUT_SGST', 'INPUT_IGST', 'OUTPUT_CGST', 'OUTPUT_SGST', 'OUTPUT_IGST')) "
				+ "order by e.entry_date, e.id limit 500", new MapSqlParameterSource("business", businessId),
				(rs, n) -> new Unlinked(rs.getString(1), rs.getLong(2), rs.getString(3), rs.getObject(4, LocalDate.class),
						rs.getInt(5)));
	}
}
