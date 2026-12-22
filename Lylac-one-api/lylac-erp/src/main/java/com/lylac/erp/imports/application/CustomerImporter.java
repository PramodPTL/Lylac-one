package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.organisation.application.GstinValidator;
import com.lylac.erp.sales.application.CustomerService;
import com.lylac.erp.sales.domain.CustomerAccount;

/** Customer accounts with credit terms and what each already owed (V9.5). */
@Component
public class CustomerImporter implements Importer {

	private final CustomerService customers;

	public CustomerImporter(CustomerService customers) {
		this.customers = customers;
	}

	@Override
	public String kind() {
		return "CUSTOMERS";
	}

	@Override
	public List<String> required() {
		return List.of("name");
	}

	@Override
	public List<String> columns() {
		return List.of("name", "phone", "email", "gstin", "state_code", "credit_allowed", "credit_limit", "credit_days",
				"opening_balance");
	}

	@Override
	public List<RowError> check(List<Map<String, String>> rows) {
		List<RowError> errors = new ArrayList<>();
		boolean mayGiveCredit = ErpContextHolder.current().has(ErpPermissions.CUSTOMERS_CREDIT);
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, errors);
			CustomerAccount a = parse(r);
			if (!mayGiveCredit && (a.isCreditAllowed() || a.getCreditLimit().signum() > 0)) {
				r.error("credit_allowed", "needs the permission to set customers' credit");
			}
		}
		return errors;
	}

	@Override
	public String commit(Long jobId, List<Map<String, String>> rows) {
		List<RowError> ignored = new ArrayList<>();
		BigDecimal owed = BigDecimal.ZERO;
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, ignored);
			CustomerAccount a = customers.create(parse(r));
			BigDecimal opening = r.money("opening_balance", false);
			if (opening != null && opening.signum() > 0) {
				customers.openingBalance(a, opening);
				owed = owed.add(opening);
			}
		}
		return rows.size() + " customers added; opening balances " + owed.setScale(2);
	}

	private static CustomerAccount parse(Cells r) {
		CustomerAccount a = new CustomerAccount();
		a.setName(r.required("name", 160));
		a.setPhone(r.optional("phone", 20));
		String email = r.optional("email", 120);
		if (email != null && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
			r.error("email", "is not an e-mail address");
		}
		a.setEmail(email);
		String gstin = r.text("gstin");
		if (gstin != null && !GstinValidator.isValid(gstin.toUpperCase())) {
			r.error("gstin", "is not a valid GSTIN");
		}
		a.setGstin(gstin);
		String state = r.text("state_code");
		if (state != null && !state.matches("\\d{2}")) {
			r.error("state_code", "has two digits");
		}
		a.setStateCode(state);
		a.setCreditAllowed(r.yesNo("credit_allowed"));
		BigDecimal limit = r.money("credit_limit", false);
		a.setCreditLimit(limit == null ? BigDecimal.ZERO : limit);
		Integer days = r.whole("credit_days", false, 1, 365);
		a.setCreditDays(days == null ? 30 : days);
		r.money("opening_balance", false);
		return a;
	}
}
