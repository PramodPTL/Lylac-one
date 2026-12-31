package com.lylac.erp.purchasing.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.purchasing.domain.Supplier;

/** GST fix plan phase 1 (B2): a supplier's GST type and its GSTIN agree. */
class SupplierGstTypeTest {

	private static final String GSTIN = "08ABCDE1234F1Z5";

	@Test
	void leftOutAGstinMeansRegularAndNoneMeansUnregistered() {
		assertEquals(Supplier.REGULAR, SupplierService.gstType(null, GSTIN));
		assertEquals(Supplier.UNREGISTERED, SupplierService.gstType(" ", null));
	}

	@Test
	void aCompositionSupplierIsRegisteredAndChargesNoGst() {
		assertEquals(Supplier.COMPOSITION, SupplierService.gstType("composition", GSTIN));
		Supplier s = new Supplier();
		s.setGstType(Supplier.COMPOSITION);
		assertEquals(false, s.chargesGst());
		s.setGstType(Supplier.REGULAR);
		assertEquals(true, s.chargesGst());
	}

	@Test
	void theTypeMustMatchTheGstin() {
		assertThrows(ErpException.class, () -> SupplierService.gstType("UNREGISTERED", GSTIN));
		assertThrows(ErpException.class, () -> SupplierService.gstType("COMPOSITION", null));
		assertThrows(ErpException.class, () -> SupplierService.gstType("REGULAR", null));
		assertThrows(ErpException.class, () -> SupplierService.gstType("EXEMPT", GSTIN));
	}
}
