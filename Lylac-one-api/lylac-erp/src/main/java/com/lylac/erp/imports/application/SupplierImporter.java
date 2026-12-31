package com.lylac.erp.imports.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.organisation.application.GstinValidator;
import com.lylac.erp.purchasing.application.SupplierService;
import com.lylac.erp.purchasing.domain.Supplier;

/** Suppliers with their terms and what the pharmacy already owed each (V9.5). */
@Component
public class SupplierImporter implements Importer {

	private final SupplierService suppliers;

	public SupplierImporter(SupplierService suppliers) {
		this.suppliers = suppliers;
	}

	@Override
	public String kind() {
		return "SUPPLIERS";
	}

	@Override
	public List<String> required() {
		return List.of("name");
	}

	@Override
	public List<String> columns() {
		return List.of("name", "gstin", "gst_type", "state_code", "phone", "email", "address", "drug_licence",
				"payment_terms_days", "opening_balance");
	}

	@Override
	public List<RowError> check(List<Map<String, String>> rows) {
		List<RowError> errors = new ArrayList<>();
		Set<String> known = new HashSet<>();
		for (Supplier s : suppliers.list(ErpContextHolder.current().businessId())) {
			if (s.getGstin() != null) {
				known.add(s.getGstin());
			}
		}
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < rows.size(); i++) {
			Cells r = new Cells(rows.get(i), i + 2, errors);
			Supplier s = parse(r);
			if (s.getGstin() != null && GstinValidator.isValid(s.getGstin())) {
				if (known.contains(s.getGstin())) {
					r.error("gstin", "belongs to a supplier you already have");
				} else if (!seen.add(s.getGstin())) {
					r.error("gstin", "appears twice in the file");
				}
			}
		}
		return errors;
	}

	@Override
	public String commit(Long jobId, List<Map<String, String>> rows) {
		List<RowError> ignored = new ArrayList<>();
		BigDecimal owed = BigDecimal.ZERO;
		for (int i = 0; i < rows.size(); i++) {
			Supplier s = suppliers.create(parse(new Cells(rows.get(i), i + 2, ignored)));
			owed = owed.add(s.getOpeningBalance());
		}
		return rows.size() + " suppliers added; opening balances " + owed.setScale(2);
	}

	private static Supplier parse(Cells r) {
		Supplier s = new Supplier();
		s.setName(r.required("name", 160));
		String gstin = r.text("gstin");
		if (gstin != null) {
			gstin = gstin.toUpperCase();
			if (!GstinValidator.isValid(gstin)) {
				r.error("gstin", "is not a valid GSTIN");
			}
		}
		s.setGstin(gstin);
		// GST fix plan B2: regular, composition or unregistered; left empty, a GSTIN means regular
		String type = r.text("gst_type");
		if (type != null) {
			type = type.trim().toUpperCase(java.util.Locale.ROOT);
			if (!List.of(Supplier.REGULAR, Supplier.COMPOSITION, Supplier.UNREGISTERED).contains(type)) {
				r.error("gst_type", "is REGULAR, COMPOSITION or UNREGISTERED");
			} else if (Supplier.UNREGISTERED.equals(type) == (gstin != null)) {
				r.error("gst_type", gstin != null ? "cannot be UNREGISTERED with a GSTIN" : "needs a GSTIN");
			}
		}
		s.setGstType(type);
		String state = r.text("state_code");
		if (state != null && !state.matches("\\d{2}")) {
			r.error("state_code", "has two digits");
		}
		s.setStateCode(state);
		s.setPhone(r.optional("phone", 20));
		s.setEmail(r.optional("email", 120));
		s.setAddress(r.optional("address", 300));
		s.setDrugLicence(r.optional("drug_licence", 60));
		Integer terms = r.whole("payment_terms_days", false, 0, 365);
		s.setPaymentTermsDays(terms == null ? 0 : terms);
		BigDecimal opening = r.money("opening_balance", false);
		s.setOpeningBalance(opening == null ? BigDecimal.ZERO : opening);
		return s;
	}
}
