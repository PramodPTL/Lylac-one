package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.purchasing.domain.Gstr2bLine;

/** Invoice lines of GSTR-2B files (GST fix plan B4 matching). */
public interface Gstr2bLineRepository extends JpaRepository<Gstr2bLine, Long> {

	List<Gstr2bLine> findByBusinessIdAndImportIdOrderByIdAsc(Integer businessId, Long importId);

	Optional<Gstr2bLine> findByBusinessIdAndId(Integer businessId, Long id);

	/** Lines of any file that hold a bill, so one bill is matched once. */
	List<Gstr2bLine> findByBusinessIdAndPurchaseInvoiceIdIn(Integer businessId, java.util.Collection<Long> purchaseInvoiceIds);

	void deleteByBusinessIdAndImportId(Integer businessId, Long importId);
}
