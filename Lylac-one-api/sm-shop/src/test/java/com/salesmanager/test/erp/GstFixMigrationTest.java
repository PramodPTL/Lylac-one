package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The GST fix plan's migrations (V40 onwards) run over a database that already holds GST data: suppliers,
 * branches, number series, invoices and journal entries written before them. Issued documents and posted
 * entries must come through unchanged; new columns get the values the plan gives.
 *
 * Each test migrates its own fresh PostgreSQL database to V39, adds rows as the code before the plan wrote
 * them, then migrates to the latest version. Nothing here runs against shared data.
 */
class GstFixMigrationTest {

	private ErpTestDatabase postgres;

	@BeforeEach
	void aDatabaseBeforeThePlan() throws SQLException {
		postgres = ErpTestDatabase.start();
		flyway("39").migrate();
		run(
				// the stores the rows below belong to (only the columns a store must have)
				"insert into salesmanager.merchant_store (merchant_id, store_code, store_email, store_name, country_id,"
						+ " currency_id, language_id) values (1, 'asha', 'a@example.com', 'Asha', 1, 1, 1),"
						+ " (2, 'asha2', 'b@example.com', 'Asha 2', 1, 1, 1), (3, 'asha3', 'c@example.com', 'Asha 3', 1, 1, 1),"
						+ " (4, 'asha4', 'd@example.com', 'Asha 4', 1, 1, 1), (9, 'other', 'e@example.com', 'Other', 1, 1, 1)",
				// a business (store 1) with its head branch, two branches and one with an odd code
				"insert into lylac_erp.erp_branch (id, business_id, created_at, store_id, code, name, state_code, head_branch,"
						+ " active, reservation_timeout_hours) values"
						+ " (1, 1, now(), 1, 'MAIN', 'Main', '08', true, true, 24),"
						+ " (2, 1, now(), 2, 'BR2', 'Station Road', '08', false, true, 24),"
						+ " (3, 1, now(), 3, 'BR12', 'Paota', '08', false, true, 24),"
						+ " (4, 1, now(), 4, 'CITYWIDE', 'Odd one', '24', false, true, 24),"
						// another business: its own MAIN gets MN1 too
						+ " (5, 9, now(), 9, 'MAIN', 'Other main', '27', true, true, 24)",
				"insert into lylac_erp.erp_supplier (id, business_id, created_at, name, gstin, state_code, payment_terms_days,"
						+ " opening_balance, active) values"
						+ " (1, 1, now(), 'Registered', '08ABCDE1234F1Z5', '08', 30, 0, true),"
						+ " (2, 1, now(), 'Local seller', null, '08', 30, 0, true)",
				"insert into lylac_erp.erp_number_series (business_id, branch_id, created_at, document_type, financial_year,"
						+ " prefix, next_value) values"
						+ " (1, 1, now(), 'SI', '2026-27', 'MAIN/SI/2026-27/', 43),"
						+ " (1, 2, now(), 'CN', '2026-27', 'BR2/CN/2026-27/', 5),"
						+ " (1, 1, now(), 'JV', '2026-27', 'MAIN/JV/2026-27/', 120)",
				// the business's settings: registered in Rajasthan
				"insert into lylac_erp.erp_business_settings (id, business_id, created_at, legal_name, fy_start_month, gst_scheme,"
						+ " gstin, state_code, currency, erp_inventory_active, prescription_enforced, credit_sales_enabled,"
						+ " max_discount_percent, expiry_alert_days, count_variance_limit, version) values"
						+ " (1, 1, now(), 'Asha Medicals', 4, 'REGULAR', '08ABCDE1234F1Z5', '08', 'INR', true, false, false, 10, 90, 50, 0)",
				// a rate the business entered before the plan
				"insert into lylac_erp.erp_gst_rate (business_id, created_at, hsn_code, rate, cess_rate, tax_category,"
						+ " effective_from) values (1, now(), '30049099', 12, 0, 'TAXABLE', '2017-07-01')",
				// an invoice issued before the plan, with its long number
				"insert into lylac_erp.erp_sales_invoice (id, business_id, branch_id, created_at, number, channel,"
						+ " customer_account_id, order_id, invoice_date, place_of_supply, taxable_total, tax_total, discount_total,"
						+ " round_off, grand_total, credit_amount) values"
						+ " (1, 1, 1, now(), 'MAIN/SI/2026-27/000042', 'ONLINE', 1, 5, '2026-12-01', '08', 100, 12, 0, 0, 112, 112)");
	}

	@AfterEach
	void stop() {
		postgres.stop();
	}

	@Test
	void phase1SupplierTypesShortCodesAndNumberSeries() throws SQLException {
		flyway("latest").migrate();

		// B2: a supplier with a GSTIN starts as regular, one without as unregistered
		assertEquals("REGULAR", text("select gst_type from lylac_erp.erp_supplier where id = 1"));
		assertEquals("UNREGISTERED", text("select gst_type from lylac_erp.erp_supplier where id = 2"));
		// and the two must agree from now on
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_supplier set gst_type = 'UNREGISTERED' where id = 1"));
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_supplier set gst_type = 'COMPOSITION' where id = 2"));

		// S3: every branch has a code of at most three characters, unique in its business
		assertEquals("MN1,BR2,B12," + hex(4) + ",MN1", text("select string_agg(short_code, ',' order by id) from lylac_erp.erp_branch"));
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_branch set short_code = 'BR2' where id = 3"));

		// the open GST series carry on under the short prefix; other series keep theirs, and so do their counters
		assertEquals("MN1/SI26/|43", text("select prefix || '|' || next_value from lylac_erp.erp_number_series"
				+ " where document_type = 'SI'"));
		assertEquals("BR2/CN26/|5", text("select prefix || '|' || next_value from lylac_erp.erp_number_series"
				+ " where document_type = 'CN'"));
		assertEquals("MAIN/JV/2026-27/|120", text("select prefix || '|' || next_value from lylac_erp.erp_number_series"
				+ " where document_type = 'JV'"));
		// the next invoice number has 15 characters
		assertEquals(15, ("MN1/SI26/" + String.format("%06d", 43)).length());

		// an issued invoice keeps its number and has no delivery method
		assertEquals("MAIN/SI/2026-27/000042|", text("select number || '|' || coalesce(delivery_method, '')"
				+ " from lylac_erp.erp_sales_invoice where id = 1"));
	}

	@Test
	void phase2TaxClassesStartEmptyAndStrictModeOff() throws SQLException {
		flyway("latest").migrate();

		// no class is loaded until a chartered accountant confirms the list, and no product has one
		assertEquals("0", text("select count(*) from lylac_erp.erp_tax_class"));
		assertEquals("0", text("select count(*) from lylac_erp.erp_product_tax_class"));
		// existing businesses keep selling unclassified products
		assertEquals("f", text("select gst_strict from lylac_erp.erp_business_settings where business_id = 1"));
		// the business's own HSN table is left as it was
		assertEquals("12.00|2017-07-01", text("select rate || '|' || effective_from from lylac_erp.erp_gst_rate"
				+ " where business_id = 1"));
		// classes are named by code, and nil-rated or exempt rates carry no tax
		run("insert into lylac_erp.erp_tax_class (id, created_at, code, name, active) values (1, now(), 'MED_STD', 'Medicine', true)");
		assertThrows(SQLException.class, () -> run("insert into lylac_erp.erp_tax_class_rate (created_at, tax_class_id, rate,"
				+ " cess_rate, tax_category, effective_from) values (now(), 1, 5, 0, 'NIL', '2025-09-22')"));
		assertThrows(SQLException.class, () -> run("insert into lylac_erp.erp_tax_class (created_at, code, name, active)"
				+ " values (now(), 'bad code', 'Bad', true)"));
	}

	@Test
	void phase3TheGstinBecomesTheFirstRegistrationAndDocumentsKeepIt() throws SQLException {
		run(
				// a posted entry for the Rajasthan invoice, and an invoice with its entry at the Gujarat branch
				"insert into lylac_erp.erp_journal_entry (id, business_id, created_at, book_id, branch_id, period_id, number,"
						+ " entry_date, source_type, source_id, total, status) values"
						+ " (10, 1, now(), 1, 1, 1, 'MAIN/JV/2026-27/000100', '2026-12-01', 'SALES_INVOICE', 1, 112, 'POSTED'),"
						+ " (11, 1, now(), 1, 4, 1, 'CIT/JV/2026-27/000001', '2026-12-02', 'SALES_INVOICE', 2, 56, 'POSTED')",
				"update lylac_erp.erp_sales_invoice set journal_entry_id = 10 where id = 1",
				"insert into lylac_erp.erp_sales_invoice (id, business_id, branch_id, created_at, number, channel,"
						+ " customer_account_id, order_id, invoice_date, place_of_supply, taxable_total, tax_total, discount_total,"
						+ " round_off, grand_total, credit_amount, journal_entry_id) values"
						+ " (2, 1, 4, now(), 'CITYWIDE/SI/2026-27/000001', 'ONLINE', 1, 6, '2026-12-02', '24', 50, 6, 0, 0, 56, 56, 11)",
				"insert into lylac_erp.erp_posting_rule (id, business_id, created_at, book_id, role, account_id) values"
						+ " (1, 1, now(), 1, 'OUTPUT_CGST', 50)");
		flyway("latest").migrate();

		// R1: the present GSTIN is the Rajasthan registration; the Rajasthan branches belong to it
		assertEquals("08|08ABCDE1234F1Z5|Asha Medicals|", text("select state_code || '|' || gstin || '|' || trade_name || '|'"
				+ " || coalesce(active_from::text, '') from lylac_erp.erp_gst_registration where business_id = 1"));
		assertEquals("1,2,3", text("select string_agg(id::text, ',' order by id) from lylac_erp.erp_branch"
				+ " where registration_id is not null"));
		// the Gujarat branch is left for its own GSTIN; the other business had no GSTIN
		assertEquals("0", text("select count(*) from lylac_erp.erp_gst_registration where business_id = 9"));

		// R2: the Rajasthan invoice keeps the GSTIN it was printed with; amounts unchanged
		assertEquals("08ABCDE1234F1Z5|112.00", text("select own_gstin || '|' || grand_total from lylac_erp.erp_sales_invoice"
				+ " where id = 1 and registration_id is not null"));
		// the Gujarat invoice is not linked to the Rajasthan GSTIN; it is listed for review
		assertEquals("|56.00", text("select coalesce(own_gstin, '') || '|' || grand_total from lylac_erp.erp_sales_invoice"
				+ " where id = 2 and registration_id is null"));
		// R3 (data): the entry of a linked document carries its registration, the other none; totals unchanged
		assertEquals("t|112.00", text("select (registration_id is not null)::text::char || '|' || total"
				+ " from lylac_erp.erp_journal_entry where id = 10"));
		assertEquals("f|56.00", text("select (registration_id is not null)::text::char || '|' || total"
				+ " from lylac_erp.erp_journal_entry where id = 11"));

		// the registration of a posted entry never changes
		assertThrows(SQLException.class, () -> runChecked("update lylac_erp.erp_journal_entry set registration_id = null where id = 10"));
		// a new GST line needs an entry with a registration once the business has one
		run("insert into lylac_erp.erp_journal_entry (id, business_id, created_at, book_id, branch_id, period_id, number,"
				+ " entry_date, source_type, total, status) values (12, 1, now(), 1, 4, 1, 'CIT/JV/2026-27/000002', '2026-12-03',"
				+ " 'MANUAL', 10, 'POSTED')");
		SQLException refused = assertThrows(SQLException.class, () -> runChecked("insert into lylac_erp.erp_journal_line"
				+ " (entry_id, business_id, line_no, account_id, branch_id, debit, credit) values (12, 1, 1, 50, 4, 0, 10)"));
		org.junit.jupiter.api.Assertions.assertTrue(refused.getMessage().contains("needs an entry with a GST registration"),
				refused.getMessage());
		// a GSTIN must start with its state code
		assertThrows(SQLException.class, () -> run("insert into lylac_erp.erp_gst_registration (business_id, created_at,"
				+ " state_code, gstin) values (1, now(), '24', '08ABCDE1234F1Z5')"));
	}

	@Test
	void phase4ReceivedBillsWithCreditWaitForTheSuppliersReturn() throws SQLException {
		run("insert into lylac_erp.erp_purchase_invoice (id, business_id, created_at, branch_id, number, supplier_id,"
				+ " supplier_invoice_no, invoice_date, status, taxable_total, tax_total, round_off, grand_total, journal_entry_id,"
				+ " version) values"
				+ " (1, 1, now(), 1, 'MAIN/PI/2026-27/000001', 1, 'R-1', '2026-11-02', 'RECEIVED', 100, 12, 0, 112, 20, 0),"
				+ " (2, 1, now(), 1, 'MAIN/PI/2026-27/000002', 2, 'L-1', '2026-11-03', 'RECEIVED', 100, 0, 0, 100, 21, 0),"
				+ " (3, 1, now(), 1, null, 1, 'R-2', '2026-11-04', 'DRAFT', 100, 12, 0, 112, null, 0)");
		flyway("latest").migrate();

		// B4: a received bill with input tax from a regular supplier is pending; one without credit, or a draft, has none
		assertEquals("1:PENDING,2:-,3:-", text("select string_agg(id || ':' || coalesce(itc_status, '-'), ',' order by id)"
				+ " from lylac_erp.erp_purchase_invoice"));
		// totals are unchanged, and no printed total is made up for old bills
		assertEquals("112.00|", text("select grand_total || '|' || coalesce(printed_total::text, '')"
				+ " from lylac_erp.erp_purchase_invoice where id = 1"));
		// blocked credit needs a reason, and only blocked credit has one
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_purchase_invoice set itc_status = 'BLOCKED' where id = 1"));
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_purchase_invoice set itc_block_reason = 'x' where id = 1"));
		// the claim month is a month
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_purchase_invoice set itc_month = '2026-11-15' where id = 1"));
	}

	@Test
	void phase5NoDeliveryTreatmentUntilOneIsChosen() throws SQLException {
		flyway("latest").migrate();
		// existing businesses keep today's behaviour: no treatment, so no delivery line on invoices
		assertEquals("-", text("select coalesce(delivery_gst_treatment, '-') from lylac_erp.erp_business_settings"
				+ " where business_id = 1"));
		assertThrows(SQLException.class, () -> run("update lylac_erp.erp_business_settings set delivery_gst_treatment = '18'"
				+ " where business_id = 1"));
		// the old invoice has no charge rows, and its total is unchanged
		assertEquals("0|112.00", text("select (select count(*) from lylac_erp.erp_sales_invoice_charge where invoice_id = 1)"
				+ " || '|' || grand_total from lylac_erp.erp_sales_invoice where id = 1"));
		// a charge is refunded on one credit note at most
		run("insert into lylac_erp.erp_sales_invoice_charge (id, invoice_id, business_id, line_no, kind, treatment, amount,"
				+ " taxable_value, gst_rate, cgst, sgst, igst, cess, tax_category) values"
				+ " (1, 1, 1, 1, 'DELIVERY', 'SAME_AS_GOODS', 40, 35.71, 12, 2.15, 2.14, 0, 0, 'TAXABLE')",
				"insert into lylac_erp.erp_sales_return_charge (return_id, business_id, invoice_charge_id, amount, taxable_value,"
						+ " gst_rate, cgst, sgst, igst, cess, tax_category) values (1, 1, 1, 40, 35.71, 12, 2.15, 2.14, 0, 0, 'TAXABLE')");
		assertThrows(SQLException.class, () -> run("insert into lylac_erp.erp_sales_return_charge (return_id, business_id,"
				+ " invoice_charge_id, amount, taxable_value, gst_rate, cgst, sgst, igst, cess, tax_category)"
				+ " values (2, 1, 1, 40, 35.71, 12, 2.15, 2.14, 0, 0, 'TAXABLE')"));
	}

	@Test
	void phase6ReversesNothingForExistingStockAndOnceForEachSource() throws SQLException {
		flyway("latest").migrate();
		// past write-offs are not reworked: the migration adds no reversals
		assertEquals("0", text("select count(*) from lylac_erp.erp_itc_reversal"));
		String reversal = "insert into lylac_erp.erp_itc_reversal (business_id, created_at, branch_id, reason, source_type,"
				+ " source_key, batch_id, units, basis, reversal_date, cgst, sgst, igst, cess) values (1, now(), 1, '%s',"
				+ " 'INVENTORY_MOVEMENT', '%s', 77, 10, 'PURCHASE', current_date, %s, 6, 0, 0)";
		run(String.format(reversal, "DAMAGED", "movement:1", "6"));
		assertThrows(SQLException.class, () -> run(String.format(reversal, "DAMAGED", "movement:1", "6")), "once per source");
		assertThrows(SQLException.class, () -> run(String.format(reversal, "GUESSED", "movement:2", "6")));
		assertThrows(SQLException.class, () -> run(String.format(reversal, "LOST", "movement:3", "-6")));
	}

	@Test
	void phase8OneGstr2bFilePerGstinAndMonth() throws SQLException {
		flyway("latest").migrate();
		assertEquals("0", text("select count(*) from lylac_erp.erp_gstr2b_import"));
		String file = "insert into lylac_erp.erp_gstr2b_import (business_id, created_at, registration_id, period, line_count,"
				+ " version) values (1, now(), 1, '%s', 0, 0)";
		run(String.format(file, "2026-11-01"));
		assertThrows(SQLException.class, () -> run(String.format(file, "2026-11-01")), "one file per GSTIN and month");
		assertThrows(SQLException.class, () -> run(String.format(file, "2026-12-15")), "a month starts on its first day");
	}

	@Test
	void phase9TransfersAddNoRowsAndCheckTheirBranchesAndStatus() throws SQLException {
		flyway("latest").migrate();
		assertEquals("0", text("select count(*) from lylac_erp.erp_stock_transfer"));
		String transfer = "insert into lylac_erp.erp_stock_transfer (business_id, created_at, number, kind, status,"
				+ " from_branch_id, to_branch_id, transfer_date, received_date, taxable_total, cgst, sgst, igst, cess,"
				+ " grand_total, version) values (1, now(), '%s', 'CHALLAN', '%s', 1, %s, current_date, %s, 0, 0, 0, 0, 0,"
				+ " 0, 0)";
		run(String.format(transfer, "DC-1", "SENT", "2", "null"));
		assertThrows(SQLException.class, () -> run(String.format(transfer, "DC-1", "SENT", "2", "null")), "number once");
		assertThrows(SQLException.class, () -> run(String.format(transfer, "DC-2", "SENT", "1", "null")), "two branches");
		assertThrows(SQLException.class, () -> run(String.format(transfer, "DC-3", "RECEIVED", "2", "null")),
				"received has a date");
	}

	/** Runs with triggers and foreign keys checked. */
	private void runChecked(String sql) throws SQLException {
		try (Connection c = connect(); Statement s = c.createStatement()) {
			s.execute(sql);
		}
	}

	private static String hex(long id) {
		return String.format("%03X", id % 4096);
	}

	private Flyway flyway(String target) {
		return Flyway.configure()
				.dataSource(postgres.url(), postgres.username(), postgres.password())
				.locations("classpath:db/migration", "classpath:db/migration-postgresql")
				.schemas("salesmanager", "lylac_storefront", "lylac_erp")
				.defaultSchema("salesmanager")
				.target(target)
				.load();
	}

	private void run(String... statements) throws SQLException {
		try (Connection c = connect(); Statement s = c.createStatement()) {
			// the rows need no real stores, customers or products
			s.execute("set session_replication_role = replica");
			for (String sql : statements) {
				s.execute(sql);
			}
		}
	}

	private String text(String sql) throws SQLException {
		try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
			rs.next();
			return rs.getString(1);
		}
	}

	private Connection connect() throws SQLException {
		return DriverManager.getConnection(postgres.url(), postgres.username(), postgres.password());
	}
}
