#!/usr/bin/env bash
# Lylac-One restore drill (plan V12.5, decision D21): proves on a laptop that the database can be brought
# back to a chosen moment from a base backup plus archived WAL (point-in-time recovery), and measures how
# long it takes. It uses throwaway Docker containers and touches no real database.
#
#   1. starts PostgreSQL 16 with WAL archiving on, and applies every Flyway migration of the API;
#   2. takes a base backup with pg_basebackup;
#   3. writes "before" rows, notes the time (the recovery target), then writes "after" rows;
#   4. stops the source, restores the base backup into a new container and replays WAL up to the target;
#   5. checks: the schema came back whole, "before" rows are there, "after" rows are not.
#
# Usage: Lylac-one-api/ops/restore-drill.sh            (needs docker; about a minute)
set -euo pipefail

IMAGE="${IMAGE:-postgres:16-alpine}"
HERE="$(cd "$(dirname "$0")" && pwd)"
DB="$HERE/../sm-shop/src/main/resources/db"
WORK="$(mktemp -d)"
SRC="lylac-drill-src-$$"
DST="lylac-drill-dst-$$"
mkdir -p "$WORK/archive" "$WORK/base"
chmod 777 "$WORK/archive" "$WORK/base"

cleanup() {
  docker rm -f "$SRC" "$DST" >/dev/null 2>&1 || true
  docker run --rm -v "$WORK:/w" "$IMAGE" sh -c 'rm -rf /w/*' >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

wait_ready() {
  for _ in $(seq 1 60); do
    if docker exec "$1" pg_isready -U postgres -q 2>/dev/null; then
      if docker exec "$1" psql -U postgres -tAc 'select 1' >/dev/null 2>&1; then return 0; fi
    fi
    sleep 1
  done
  echo "database $1 did not come up"; docker logs "$1" | tail -20; exit 1
}
sql() { docker exec -i "$1" psql -U postgres -d lylac -v ON_ERROR_STOP=1 -qtA "${@:2}"; }

echo "== 1. source database with WAL archiving"
docker run -d --name "$SRC" -e POSTGRES_PASSWORD=drill -e POSTGRES_DB=lylac \
  -v "$WORK/archive:/archive" -v "$WORK/base:/base" "$IMAGE" \
  -c wal_level=replica -c archive_mode=on -c 'archive_command=cp %p /archive/%f' -c archive_timeout=30 >/dev/null
wait_ready "$SRC"
# the same order Flyway uses: db/migration (V1) then db/migration-postgresql, by version, with the ERP schema
sql "$SRC" -c "create schema if not exists lylac_erp; set search_path = salesmanager" >/dev/null
count=0
for f in $( (cd "$DB" && ls migration/*.sql migration-postgresql/*.sql) | awk -F'__' '{split($1, a, "/V"); print a[2] " " $0}' | sort -n | cut -d' ' -f2); do
  { echo "set search_path = salesmanager;"; cat "$DB/$f"; } | sql "$SRC" >/dev/null
  count=$((count + 1))
done
echo "   applied $count migrations"
TABLES=$(sql "$SRC" -c "select count(*) from information_schema.tables where table_schema in ('salesmanager','lylac_erp','lylac_storefront')")
echo "   $TABLES tables"
sql "$SRC" -c "create schema drill; create table drill.marker (id serial primary key, phase text not null, at timestamptz not null default clock_timestamp())"

echo "== 2. base backup"
docker exec "$SRC" sh -c 'pg_basebackup -U postgres -D /base/data -Fp -X stream -c fast' >/dev/null
echo "   done"

echo "== 3. writes before and after the recovery target"
sql "$SRC" -c "insert into drill.marker (phase) select 'before' from generate_series(1, 500)"
sql "$SRC" -c "select pg_switch_wal()" >/dev/null
sleep 2
TARGET=$(sql "$SRC" -c "select clock_timestamp()")
sleep 2
sql "$SRC" -c "insert into drill.marker (phase) select 'after' from generate_series(1, 300)"
sql "$SRC" -c "select pg_switch_wal()" >/dev/null
sleep 3
echo "   recovery target: $TARGET"
docker stop "$SRC" >/dev/null   # archives the last WAL on shutdown

echo "== 4. restore into a new server and replay WAL to the target"
START=$(date +%s)
docker run --rm -v "$WORK/base:/base" "$IMAGE" sh -c "
  touch /base/data/recovery.signal
  cat >> /base/data/postgresql.auto.conf <<CONF
restore_command = 'cp /archive/%f %p'
recovery_target_time = '$TARGET'
recovery_target_action = 'promote'
archive_mode = off
CONF
  chown -R 70:70 /base/data 2>/dev/null || chown -R postgres:postgres /base/data; chmod 700 /base/data"
docker run -d --name "$DST" -e POSTGRES_PASSWORD=drill -e PGDATA=/base/data \
  -v "$WORK/base:/base" -v "$WORK/archive:/archive" "$IMAGE" >/dev/null
for _ in $(seq 1 90); do
  if docker exec "$DST" psql -U postgres -d lylac -tAc 'select not pg_is_in_recovery()' 2>/dev/null | grep -q t; then break; fi
  sleep 1
done
ELAPSED=$(( $(date +%s) - START ))

echo "== 5. checks"
GOT_TABLES=$(sql "$DST" -c "select count(*) from information_schema.tables where table_schema in ('salesmanager','lylac_erp','lylac_storefront')")
BEFORE=$(sql "$DST" -c "select count(*) from drill.marker where phase = 'before'")
AFTER=$(sql "$DST" -c "select count(*) from drill.marker where phase = 'after'")
FLYWAY=$(sql "$DST" -c "select count(*) from information_schema.tables where table_schema = 'lylac_erp'")
echo "   tables: $GOT_TABLES of $TABLES (lylac_erp: $FLYWAY)"
echo "   rows written before the target: $BEFORE of 500"
echo "   rows written after the target:  $AFTER (expected 0)"
echo "   restore and replay took ${ELAPSED}s"
if [ "$GOT_TABLES" = "$TABLES" ] && [ "$BEFORE" = "500" ] && [ "$AFTER" = "0" ]; then
  echo "RESTORE DRILL PASSED"
else
  echo "RESTORE DRILL FAILED"; exit 1
fi
