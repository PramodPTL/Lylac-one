# Backup, point-in-time recovery and restore (plan V12.5, decision D21)

Nothing is deployed yet, so this is the runbook to follow once a database exists, plus a drill that proves the
procedure on a laptop. Targets, as recommended in D21 and still to be confirmed by the owner: **RPO 15 minutes**
(at most 15 minutes of work lost) and **RTO 4 hours** (service back within 4 hours).

## What to set up on the real database

- **Managed PostgreSQL 16 in an Indian region with point-in-time recovery (PITR) on.** Managed services keep a daily
  base backup and the write-ahead log (WAL) continuously, which gives recovery to any second inside the retention
  window. Set retention to at least 14 days.
- **Archive WAL at least every 5 minutes** (`archive_timeout = 300` on self-hosted servers; managed services stream it).
  That keeps the RPO under 15 minutes even on a quiet night.
- **A weekly logical dump** (`pg_dump -Fc`) kept for 12 months in separate storage, for restoring one pharmacy's data
  or reading old records without touching production.
- **Encryption at rest and in transit**, and backups in a different account or bucket from the database, so one
  compromised key cannot delete both.
- **Alerts** when a backup or WAL archive has not completed in 30 minutes.

## How to restore

1. Decide the moment to return to (just before the bad change, or the latest point for a lost server). Write it down
   in UTC.
2. Restore into a **new** instance from the provider's PITR screen (or, self-hosted, from the latest base backup with
   `recovery_target_time` and `restore_command` pointing at the WAL archive). Never restore over the live database.
3. Check the restored database: Flyway's `flyway_schema_history` shows the expected latest version; row counts of
   `lylac_erp.erp_journal_entry`, `erp_sales_invoice` and `salesmanager.orders` look right for the moment chosen; the
   ERP trial balance balances (`GET /api/v1/private/erp/accounting/trial-balance`).
4. Point the API at the new instance (change `SPRING_DATASOURCE_URL`), restart, and confirm sign-in and one ERP read.
5. Keep the old instance, read-only, for a week to recover anything written after the restore point by hand.
6. Record the times: when the problem started, when the restore began and ended, and the data window lost.

## The drill

`Lylac-one-api/ops/restore-drill.sh` runs the whole procedure in throwaway Docker containers: PostgreSQL 16 with WAL
archiving, all 21 Flyway migrations applied (164 tables), a base backup with `pg_basebackup`, rows written before and
after a chosen moment, then a restore into a new server replaying WAL to that moment. It passes when the schema comes
back whole, the rows written before the moment are there and the rows written after it are not.

Last run on 2026-12-22: passed; 164 of 164 tables, 500 of 500 rows before the target, 0 rows after it, restore and
replay in about 2 seconds on a laptop (a real database of production size will take longer; the 4-hour RTO leaves room).

Still to do once hosting exists: run a restore drill on the real provider every quarter and record the measured RPO
and RTO here.
