# 0041. Customer address book in the Lylac schema; the embedded address mirrors the default

- **Status:** Accepted
- **Date:** 2026-12-23
- **Decided by:** Pramod (accepted on Pramod's delegation to Claude's recommendation, in his message of 2026-12-23 approving the customer frontend phase plans and their new tables)
- **Related:** [0001](0001-shopizer-as-backend-foundation.md), [0004](0004-platform-wide-customer-accounts.md), [0017](0017-customer-store-links.md), [customer frontend Phase 3 plan](../customer-frontend/customer-frontend-phase-3-plan.md), [data-model.md](../architecture/data-model.md)

## Context and problem
A customer account holds one billing and one delivery address, embedded in `salesmanager.customer` (`Customer.billing`, `Customer.delivery`). Signed-in orders copy those two addresses (`OrderFacadeImpl`), so the storefront saves the address typed at checkout onto the account before each order, overwriting the previous one. Customers who order to home and to work, or for a parent, retype addresses and can send an order to the wrong place. Admin screens, guest checkout and older clients read and write the embedded fields, and accounts work at every store (ADR 0004, 0017).

## Decision
Add an address book: table `lylac_storefront.customer_address` (one row per saved address, owned by one customer, at most 10, one marked default, labels HOME, WORK or OTHER with a short custom name), served under `/api/v1/auth/customer/addresses` to the signed-in customer only. The embedded `Customer.delivery` (and the address part of `Customer.billing`) stays as the **mirror of the default address**: creating the first address, editing the default or making another one the default updates the embedded fields in the same transaction. The existing `PATCH /api/v1/auth/customer/address` keeps working and updates the default address too. A signed-in checkout may name a saved address (`deliveryAddressId`); the order then takes that address after an owner check, and the account is not overwritten. Existing customers get their current delivery address (else billing address) copied in as their default by the migration.

## Alternatives considered
- **More columns or a second embedded address on `customer`:** changes a Shopizer table, where Lylac additions go in their own schema (data-model.md) and does not scale past two addresses.
- **Drop the embedded address and read only the book:** every admin screen, guest flow and older client would have to change at once.
- **Keep the book on the device:** lost across devices and on sign-out, and the checkout would still overwrite the account.

## Consequences and trade-offs
- Repeat checkout picks a saved address; orders keep their own copy as before, so deleting an address never changes an order.
- Two places hold the default address; only the address service writes both, inside one transaction. A direct write to the embedded fields by an admin screen is not copied back to the book until the customer next saves an address (known gap, logged).
- Addresses are personal data: they are private to the customer (no admin or pharmacy endpoint lists them) and are deleted with the account (foreign key with `ON DELETE CASCADE`, and explicitly in `CustomerServiceImpl.delete`).
- Migration `V26__customer_address_book.sql` creates the table, a partial unique index that allows one default per customer, and the data copy.
