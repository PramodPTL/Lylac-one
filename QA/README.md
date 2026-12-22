# QA pass (phases 0 to 10)

- MASTER_TEST_PLAN.md: every case with expected and actual result and status.
- TEST_PROGRESS.md: counts per phase and the build and test results.
- BUG_TRACKER.md: fixed and open defects, with reproduction, root cause and regression test.
- ARCHITECTURE_RISKS.md: risks and future dependencies.
- api-probe/: the live API probe. Run against a LOCAL backend only (profile postgres,dev, signup on):
  `MAIL_SINK=<smtp catcher file> PSQL="psql ..." LYLAC_JWT_ADMIN_SECRET=... LYLAC_JWT_CUSTOMER_SECRET=... node QA/api-probe/probe.mjs`
  Give the backend and the probe the same JWT secrets, each at least 64 bytes: `dev` replaces shorter ones with random secrets, and then P6-06 and P6-07 pass for the wrong reason. P10-08 locks a made-up account for 15 minutes; restart the backend before running the probe again within that time if you change it to a real account.
  It creates its own test pharmacies, owners and customers (suffix per run) and writes results/api-probe-results.json.
- tools/render-plan.mjs: rebuilds the plan and progress files from the results.
