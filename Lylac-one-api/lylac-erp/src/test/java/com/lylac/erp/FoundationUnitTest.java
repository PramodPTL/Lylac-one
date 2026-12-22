package com.lylac.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.domain.FinancialYear;
import com.lylac.erp.jobs.domain.BackgroundJob;
import com.lylac.erp.jobs.domain.JobStatus;
import com.lylac.erp.organisation.application.GstinValidator;
import com.lylac.erp.organisation.domain.Branch;

class FoundationUnitTest {

	@Test
	void financialYearRunsAprilToMarch() {
		FinancialYear fy = FinancialYear.of(LocalDate.of(2027, 3, 31), 4);
		assertEquals(LocalDate.of(2026, 4, 1), fy.start());
		assertEquals(LocalDate.of(2027, 3, 31), fy.end());
		assertEquals("2026-27", fy.label());
		assertEquals("2027-28", FinancialYear.of(LocalDate.of(2027, 4, 1), 4).label());
		assertEquals("2026", FinancialYear.of(LocalDate.of(2026, 6, 1), 1).label());
	}

	@Test
	void gstinNeedsTheRightFormatAndCheckCharacter() {
		String first14 = "27AAPFU0939F1Z";
		String valid = first14 + GstinValidator.checkChar(first14);
		assertTrue(GstinValidator.isValid(valid));
		char wrong = valid.charAt(14) == 'A' ? 'B' : 'A';
		assertFalse(GstinValidator.isValid(first14 + wrong));
		assertFalse(GstinValidator.isValid("27AAPFU0939F1Y5"));
		assertFalse(GstinValidator.isValid("99"));
		assertFalse(GstinValidator.isValid(null));
	}

	@Test
	void jobsBackOffThenFail() {
		BackgroundJob job = new BackgroundJob();
		for (int i = 1; i < BackgroundJob.MAX_ATTEMPTS; i++) {
			job.start();
			job.fail("boom");
			assertEquals(JobStatus.PENDING, job.getStatus());
		}
		job.start();
		job.fail("boom");
		assertEquals(JobStatus.FAILED, job.getStatus());
		assertEquals(BackgroundJob.MAX_ATTEMPTS, job.getAttempts());
	}

	@Test
	void businessAndBranchOfARecordNeverChange() {
		Branch b = new Branch();
		b.setBusinessId(1);
		b.setBusinessId(1);
		assertThrows(IllegalStateException.class, () -> b.setBusinessId(2));
	}

	@Test
	void ownerHoldsEveryPermissionAndOthersOnlyTheirs() {
		ErpContext owner = new ErpContext(1L, "o", 1, 1, "MAIN", true, false, false, Set.of(), Set.of(1));
		ErpContext cashier = new ErpContext(2L, "c", 1, 2, "BR2", false, false, false, Set.of("pos.sell"), Set.of(2));
		assertTrue(owner.has("accounting.journal"));
		assertTrue(cashier.has("pos.sell"));
		assertFalse(cashier.has("accounting.journal"));
		assertFalse(cashier.canActIn(1));
	}
}
