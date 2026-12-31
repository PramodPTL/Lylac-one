package com.lylac.erp.accounting.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read side of the books (plan V3.6): trial balance and account ledger, summed in the database.
 * Every query takes the business id; the branch is optional (D24: branch figures from one book).
 */
@Repository
public class LedgerQuery {

	public record AccountTotal(Long accountId, BigDecimal debit, BigDecimal credit) {
	}

	public record LedgerLine(Long entryId, String number, LocalDate entryDate, String sourceType, String narration,
			Integer branchId, BigDecimal debit, BigDecimal credit, String description) {
	}

	private final NamedParameterJdbcTemplate jdbc;

	public LedgerQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Debit and credit totals per account for entries dated from {@code from} (null: the beginning) to {@code to}. */
	public List<AccountTotal> totals(Integer businessId, Long bookId, LocalDate from, LocalDate to, Integer branchId) {
		MapSqlParameterSource p = params(businessId, bookId, from, to, branchId);
		return jdbc.query("select l.account_id, sum(l.debit) d, sum(l.credit) c from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_journal_entry e on e.id = l.entry_id "
				+ "where l.business_id = :business and e.business_id = :business and e.book_id = :book "
				+ "and e.entry_date <= :to and (cast(:from as date) is null or e.entry_date >= cast(:from as date)) "
				+ "and (cast(:branch as integer) is null or l.branch_id = cast(:branch as integer)) "
				+ "group by l.account_id",
				p, (rs, n) -> new AccountTotal(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3)));
	}

	/**
	 * Debit and credit totals per account for entries posted under one GST registration, dated {@code from} to
	 * {@code to} (GST fix plan R3: a return is checked only against its own GSTIN's entries).
	 */
	public List<AccountTotal> registrationTotals(Integer businessId, Long bookId, LocalDate from, LocalDate to,
			Long registrationId) {
		MapSqlParameterSource p = params(businessId, bookId, from, to, null).addValue("registration", registrationId);
		return jdbc.query("select l.account_id, sum(l.debit) d, sum(l.credit) c from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_journal_entry e on e.id = l.entry_id "
				+ "where l.business_id = :business and e.business_id = :business and e.book_id = :book "
				+ "and e.entry_date <= :to and (cast(:from as date) is null or e.entry_date >= cast(:from as date)) "
				+ "and e.registration_id = :registration group by l.account_id",
				p, (rs, n) -> new AccountTotal(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3)));
	}

	public List<LedgerLine> lines(Integer businessId, Long bookId, Long accountId, LocalDate from, LocalDate to,
			Integer branchId, int limit) {
		MapSqlParameterSource p = params(businessId, bookId, from, to, branchId).addValue("account", accountId)
				.addValue("limit", limit);
		return jdbc.query("select e.id, e.number, e.entry_date, e.source_type, e.narration, l.branch_id, l.debit, "
				+ "l.credit, l.description from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_journal_entry e on e.id = l.entry_id "
				+ "where l.business_id = :business and e.business_id = :business and e.book_id = :book "
				+ "and l.account_id = :account and e.entry_date <= :to "
				+ "and (cast(:from as date) is null or e.entry_date >= cast(:from as date)) "
				+ "and (cast(:branch as integer) is null or l.branch_id = cast(:branch as integer)) "
				+ "order by e.entry_date, e.id, l.line_no limit :limit",
				p, (rs, n) -> new LedgerLine(rs.getLong(1), rs.getString(2), rs.getObject(3, LocalDate.class),
						rs.getString(4), rs.getString(5), rs.getInt(6), rs.getBigDecimal(7), rs.getBigDecimal(8),
						rs.getString(9)));
	}

	/** Lines of one party (a supplier, a customer) on one account, oldest first. */
	public List<LedgerLine> partyLines(Integer businessId, Long accountId, String partyType, Long partyId, int limit) {
		MapSqlParameterSource p = new MapSqlParameterSource().addValue("business", businessId)
				.addValue("account", accountId).addValue("type", partyType).addValue("party", partyId)
				.addValue("limit", limit);
		return jdbc.query("select e.id, e.number, e.entry_date, e.source_type, e.narration, l.branch_id, l.debit, "
				+ "l.credit, l.description from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_journal_entry e on e.id = l.entry_id "
				+ "where l.business_id = :business and e.business_id = :business and l.account_id = :account "
				+ "and l.party_type = :type and l.party_id = :party order by e.entry_date, e.id, l.line_no limit :limit",
				p, (rs, n) -> new LedgerLine(rs.getLong(1), rs.getString(2), rs.getObject(3, LocalDate.class),
						rs.getString(4), rs.getString(5), rs.getInt(6), rs.getBigDecimal(7), rs.getBigDecimal(8),
						rs.getString(9)));
	}

	/** Credit minus debit of every party of a type on one account (a payable's balances by supplier). */
	public java.util.Map<Long, BigDecimal> partyBalances(Integer businessId, Long accountId, String partyType) {
		java.util.Map<Long, BigDecimal> out = new java.util.HashMap<>();
		jdbc.query("select l.party_id, sum(l.credit - l.debit) from lylac_erp.erp_journal_line l "
				+ "where l.business_id = :business and l.account_id = :account and l.party_type = :type "
				+ "group by l.party_id",
				new MapSqlParameterSource().addValue("business", businessId).addValue("account", accountId)
						.addValue("type", partyType),
				rs -> {
					out.put(rs.getLong(1), rs.getBigDecimal(2));
				});
		return out;
	}

	/** Whether any journal line uses the account (an account with lines cannot be deactivated or retyped). */
	public boolean used(Integer businessId, Long accountId) {
		Boolean any = jdbc.queryForObject("select exists (select 1 from lylac_erp.erp_journal_line "
				+ "where business_id = :business and account_id = :account)",
				new MapSqlParameterSource("business", businessId).addValue("account", accountId), Boolean.class);
		return Boolean.TRUE.equals(any);
	}

	private static MapSqlParameterSource params(Integer businessId, Long bookId, LocalDate from, LocalDate to,
			Integer branchId) {
		return new MapSqlParameterSource().addValue("business", businessId).addValue("book", bookId)
				.addValue("from", from, java.sql.Types.DATE).addValue("to", to, java.sql.Types.DATE)
				.addValue("branch", branchId, java.sql.Types.INTEGER);
	}
}
