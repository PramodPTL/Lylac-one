# Rupees everywhere: plan

**Read when:** a price shows in another currency, or you change how prices or store defaults work.
**Skip when:** the task is about GST or units.
**Asked for by:** Pramod, 2027-01-02: convert the currency to INR on the storefront and the brand pages.

## The problem
Lylac-One sells only in India, but a shopper could see `CA$`.

| Where | What it shows | Source |
|---|---|---|
| Product cards, product page, `/medicines` (brand pages) | Always `₹` in front of the number | Fixed text in the storefront |
| Cart, mini cart, checkout, offers, free delivery hint | The pharmacy's own currency | `MERCHANT_STORE.CURRENCY_ID` |
| Order history and order details | The currency saved on the order | `ORDERS.CURRENCY_ID` |

A database made before 2026-12-31 was seeded with a Canadian store, and every pharmacy made in the admin copied its currency.
Two defaults in the code were also foreign: a store saved with no currency got USD, and a state list asked for with no country gave Canada's.

## Steps
1. **Stores:** migration `V56__stores_in_rupees.sql` moves every store that is in CAD or USD, the two built-in defaults, to INR.
2. **Defaults:** `Constants.DEFAULT_CURRENCY` is INR and `Constants.DEFAULT_COUNTRY` is IN.
3. **Storefront:** `formatMoney` shows rupees when the backend sends no currency, where it showed a bare number.
4. **Tests:** `StoresInRupeesMigrationTest`, `PersistableMerchantStorePopulatorTest`, `cartEngine` unit tests.

## What does not change
- **Amounts.** Only the currency changes: a product at 100 stays 100. A price that was really typed in dollars must be corrected by hand.
- **Orders already placed.** They keep the currency they were placed in, because an order is a record.
- **A store in any other currency.** Somebody chose it, so it is left as it is.
- **The store's country and state.** An old store may still be in Canada there. The pharmacy sets India and its state in the store's details, because GST needs the right state.

## Check after the release
Restart the backend once, so the migration runs. Open the cart of each pharmacy: every amount starts with `₹`.
