package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.access.infrastructure.ErpRoleRepository;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.entitlement.application.EntitlementService;
import com.lylac.erp.jobs.application.JobService;
import com.lylac.erp.jobs.application.JobWorker;
import com.lylac.erp.jobs.application.PingJobHandler;
import com.lylac.erp.jobs.domain.BackgroundJob;
import com.lylac.erp.jobs.domain.JobStatus;
import com.lylac.erp.jobs.infrastructure.BackgroundJobRepository;
import com.lylac.erp.numbering.application.NumberingService;

/** Phase 1 acceptance criteria (implementation-plan.md, phase 1) on PostgreSQL. */
class ErpFoundationIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";

	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private NumberingService numbering;
	@Autowired
	private EntitlementService entitlements;
	@Autowired
	private ErpRoleRepository roles;
	@Autowired
	private JobService jobService;
	@Autowired
	private JobWorker worker;
	@Autowired
	private BackgroundJobRepository jobs;

	@Test
	void ownerActivatesTheErpAndGetsTheHeadBranchAndSeededRoles() {
		Pharmacy p = signupPharmacy("ACT");
		Map<String, Object> before = get(ERP + "/context", p.owner());
		assertEquals(false, before.get("activated"));
		assertEquals(true, before.get("owner"));
		// every other ERP endpoint waits for activation
		assertEquals(409, status(HttpMethod.GET, ERP + "/roles", p.owner(), null));

		post(ERP + "/activation", p.owner(), null);
		Map<String, Object> after = get(ERP + "/context", p.owner());
		assertEquals(true, after.get("activated"));
		assertEquals(p.businessId(), after.get("branchId"));
		assertEquals("MAIN", after.get("branchCode"));
		assertEquals(1, ((List<?>) after.get("branches")).size());
		assertTrue(((List<?>) after.get("features")).contains("inventory"));

		List<Map<String, Object>> seeded = getList(ERP + "/roles", p.owner());
		Set<Object> codes = new TreeSet<>();
		seeded.forEach(r -> codes.add(r.get("code")));
		assertEquals(Set.of("CASHIER", "MANAGER", "PHARMACIST"), codes);

		// activating twice changes nothing
		post(ERP + "/activation", p.owner(), null);
		assertEquals(3, getList(ERP + "/roles", p.owner()).size());
	}

	@Test
	void anotherBusinessGetsNotFoundForEveryRecordOfThisOne() throws Exception {
		Pharmacy a = activatedPharmacy("ISOA");
		Pharmacy b = activatedPharmacy("ISOB");
		Long roleOfA = ((Number) getList(ERP + "/roles", a.owner()).get(0).get("id")).longValue();

		// B cannot change A's role, nor act in A's branch by naming it
		assertEquals(404, status(HttpMethod.PUT, ERP + "/roles/" + roleOfA, b.owner(),
				Map.of("name", "Taken over", "permissions", List.of())));
		assertEquals(404, status(HttpMethod.GET, ERP + "/context", inBranch(b.owner(), a.businessId()), null));
		assertEquals(404, status(HttpMethod.PUT, ERP + "/branches/" + a.businessId(), b.owner(),
				Map.of("name", "x")));
		// an id of A's in a request body is refused too
		assertEquals(404, status(HttpMethod.POST, ERP + "/employees/assignments", b.owner(),
				Map.of("userId", 1, "branchId", a.businessId(), "roleId", roleOfA)));
		// B's lists hold only B's records
		for (Map<String, Object> role : getList(ERP + "/roles", b.owner())) {
			assertFalse(roleOfA.equals(((Number) role.get("id")).longValue()));
		}
	}

	@Test
	void aCashierOfOneBranchCannotActInAnotherBranchAndLacksManagerPermissions() throws Exception {
		Pharmacy p = activatedPharmacy("BRISO");
		Integer branch2 = addBranch(p, "Second branch");
		String branch2Code = ((List<Map<String, Object>>) get(ERP + "/context", p.owner()).get("branches")).stream()
				.filter(b -> branch2.equals(b.get("id"))).findFirst().map(b -> (String) b.get("code")).orElseThrow();
		assertTrue(branch2Code.startsWith("BR"));

		List<Map<String, Object>> employees = getList(ERP + "/employees", p.owner());
		Long cashierRole = getList(ERP + "/roles", p.owner()).stream().filter(r -> "CASHIER".equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();

		String branchStoreCode = jdbc.queryForObject(
				"select store_code from salesmanager.merchant_store where merchant_id = ?", String.class, branch2);
		Employee cashier = addEmployee(branch2, branchStoreCode);
		// no role yet: the cashier is not in the ERP at all
		assertEquals(404, status(HttpMethod.GET, ERP + "/context", cashier.headers(), null));

		post(ERP + "/employees/assignments", p.owner(),
				Map.of("userId", cashier.userId(), "branchId", branch2, "roleId", cashierRole));
		Map<String, Object> context = get(ERP + "/context", cashier.headers());
		assertEquals(branch2, context.get("branchId"));
		assertEquals(false, context.get("owner"));
		assertTrue(((List<?>) context.get("permissions")).contains("pos.sell"));

		// the head branch is not theirs
		assertEquals(404, status(HttpMethod.GET, ERP + "/context", inBranch(cashier.headers(), p.businessId()), null));
		// managers' screens are not theirs
		assertEquals(403, status(HttpMethod.GET, ERP + "/roles", cashier.headers(), null));
		assertEquals(403, status(HttpMethod.PUT, ERP + "/configuration", cashier.headers(), Map.of()));
		assertTrue(employees.size() >= 1);
	}

	@Test
	void aFeatureOutsideThePlanIsRefusedAndLeavesTheMenu() {
		Pharmacy p = activatedPharmacy("PLAN");
		assertEquals(200, status(HttpMethod.GET, ERP + "/roles", p.owner(), null));
		entitlements.suspend(p.businessId());
		assertEquals(403, status(HttpMethod.GET, ERP + "/roles", p.owner(), null));
		assertTrue(((List<?>) get(ERP + "/context", p.owner()).get("features")).isEmpty());
	}

	/** Audit LYL-BE-006: without it each connection plans a product query of 36 tables ten times over. */
	@Test
	void connectionsReuseTheirQueryPlans() {
		assertEquals("force_generic_plan", jdbc.queryForObject("show plan_cache_mode", String.class));
	}

	@Test
	void auditEventsCannotBeUpdatedOrDeletedByTheApplicationUser() {
		Pharmacy p = activatedPharmacy("AUD");
		Long id = jdbc.queryForObject(
				"select max(id) from lylac_erp.erp_audit_event where business_id = ?", Long.class, p.businessId());
		assertTrue(id != null);
		assertThrows(Exception.class,
				() -> jdbc.update("update lylac_erp.erp_audit_event set action = 'X' where id = ?", id));
		assertThrows(Exception.class, () -> jdbc.update("delete from lylac_erp.erp_audit_event where id = ?", id));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_audit_event where id = ?",
				Integer.class, id));
		List<Map<String, Object>> audit = getList(ERP + "/audit", p.owner());
		assertTrue(audit.stream().anyMatch(e -> "ERP_ACTIVATED".equals(e.get("action"))));

		// sign-in history: successes and failures, kept even though the failed request answers 401
		assertEquals(401, rest.postForEntity("/api/v1/private/login",
				Map.of("username", p.ownerEmail(), "password", "wrong-password"), String.class).getStatusCode().value());
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_audit_event where business_id = ? "
				+ "and action = 'SIGN_IN_FAILED'", Integer.class, p.businessId()));
		assertTrue(jdbc.queryForObject("select count(*) from lylac_erp.erp_audit_event where business_id = ? "
				+ "and action = 'SIGN_IN' and ip_address is not null", Integer.class, p.businessId()) >= 1);
	}

	@Test
	void fiftyParallelAllocationsGiveFiftyDistinctConsecutiveNumbers() throws Exception {
		Pharmacy p = activatedPharmacy("NUM");
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		ErpContext context = ErpContext.system(p.businessId(), p.businessId());
		LocalDate day = LocalDate.of(2026, 12, 22);
		ExecutorService pool = Executors.newFixedThreadPool(25);
		List<Future<String>> results = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			Callable<String> allocate = () -> ErpContextHolder.callAs(context,
					() -> tx.execute(s -> numbering.next("SI", day)));
			results.add(pool.submit(allocate));
		}
		Set<String> numbers = new TreeSet<>();
		for (Future<String> f : results) {
			numbers.add(f.get());
		}
		pool.shutdown();
		assertEquals(50, numbers.size());
		List<String> expected = new ArrayList<>();
		for (int i = 1; i <= 50; i++) {
			// a GST document number: branch short code, type and year, at most 16 characters (GST fix plan S3)
			expected.add(String.format("MN1/SI26/%06d", i));
		}
		assertEquals(expected, new ArrayList<>(numbers));
	}

	@Test
	void theTenantFilterHidesOtherBusinessesFromAQueryWithoutABusinessId() {
		Pharmacy a = activatedPharmacy("FLTA");
		Pharmacy b = activatedPharmacy("FLTB");
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		// findAll has no business id; inside A's context the filter keeps only A's rows
		List<Integer> seen = ErpContextHolder.callAs(ErpContext.system(a.businessId(), a.businessId()),
				() -> tx.execute(s -> roles.findAll().stream().map(r -> r.getBusinessId()).distinct().toList()));
		assertEquals(List.of(a.businessId()), seen);
		assertFalse(seen.contains(b.businessId()));
	}

	@Test
	void jobsAreIdempotentByKeyAndRetryWithBackOff() {
		String key = unique("ping");
		BackgroundJob first = jobService.enqueue(PingJobHandler.TYPE, "hello", key, null, null);
		BackgroundJob second = jobService.enqueue(PingJobHandler.TYPE, "hello", key, null, null);
		assertEquals(first.getId(), second.getId());

		String failKey = unique("ping-fail");
		BackgroundJob failing = jobService.enqueue(PingJobHandler.TYPE, "fail", failKey, null, null);
		worker.runOnce();
		BackgroundJob done = jobs.findById(first.getId()).orElseThrow();
		assertEquals(JobStatus.DONE, done.getStatus());
		assertEquals("pong hello", done.getResult());
		BackgroundJob retried = jobs.findById(failing.getId()).orElseThrow();
		assertEquals(JobStatus.PENDING, retried.getStatus());
		assertEquals(1, retried.getAttempts());
		assertTrue(retried.getNextRunAt().isAfter(java.time.Instant.now()));
	}
}
