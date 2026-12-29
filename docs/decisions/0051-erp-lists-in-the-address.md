# 0051. ERP work lists keep their place in the address, 25 rows a page

- **Status:** Accepted
- **Date:** 2026-12-30
- **Decided by:** owner (Pramod), 2026-12-30, in the brief for the ERP gaps and by approving its plan
- **Related:** [0050](0050-list-paging-filtering-and-sorting.md) (which this extends for three lists), [admin-architecture.md](../architecture/admin-architecture.md)

## Context and problem
ADR 0050 keeps the place of ERP lists in the browser tab's session, with page sizes 10, 20, 50 and 100. For the lists staff work through (expiring stock, imported files, the audit trail) the owner wants refresh and Back to work, a link that shows the same rows, and page sizes 25, 50 and 100.

## Decision
- The expiry list, the list of imported files and the audit trail keep page, size, sort and filters in the address. They offer 25, 50 and 100 rows and start with 25. The API contract of ADR 0050 is unchanged.
- They share one class, `AddressList` (`shared/utils/address-list.ts`): a `PagedList` whose choices only change the address, and which reads the address whenever it changes. `<ngx-erp-table [list]>` and `ngx-filter-bar` draw it like any other list.
- A screen with tabs keeps the open tab in the address as `tab`. Opening another tab drops the list's own parameters.
- Every other list keeps what ADR 0050 decided.

## Alternatives considered
- **Move every ERP list to the address:** consistent, but it changes screens nobody asked to change. A list can be moved later by using `AddressList`.
- **Keep the session and also write the address:** two places to disagree.

## Consequences and trade-offs
- Search text and filters of these lists appear in the browser history. They hold product, batch, file and staff names; do not use `AddressList` for a list filtered by customer data.
- The two sets of page sizes stay side by side until the owner chooses one for all lists.
