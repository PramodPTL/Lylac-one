# 0020. Pharmacies deliver their own orders; customers follow the order by status, not live location

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-22, accepting the decision as built
- **Related:** [0003](0003-merchantstore-is-the-tenant-boundary.md), [0005](0005-shared-cart-split-into-store-orders.md), [product-brief.md](../product/product-brief.md) (open question: who delivers), [data-model.md](../architecture/data-model.md#cart-and-order)

## Context and problem
The product brief leaves delivery out of v1 and asks who delivers. The plan's phase 8 asks for delivery and live order tracking.

What the code has today:
- Per store delivery settings: `StoreDeliveryConfig` (`deliveryEnabled`, `deliveryRadiusKm`, `minimumOrderAmount`, `deliveryCharge`, `freeDeliveryAbove`, `estimatedDeliveryMin`/`Max`, `sameDayDelivery`, `expressDelivery`, `pickupEnabled`) and `StoreDeliveryZone` (zone, postal code, charge, minimum, free-above, estimate). The storefront shows them on store pages.
- Shopizer shipping modules, including `StorePickupShippingQuote`, `PriceByDistanceShippingQuoteRules` and `CustomShippingQuoteRules`.
- `Order.status` is the enum `OrderStatus` (`ORDERED`, `PROCESSED`, `DELIVERED`, `REFUNDED`, `CANCELED`), stored as a string in `ORDER_STATUS`, with a history in `OrderStatusHistory`. The account's order pages show the status (plan module 5.4).

## Decision
- **The pharmacy delivers its own orders**, with its own staff or its own courier arrangement, inside its delivery zones. The platform does not run a delivery fleet or book couriers in the first version. Customers can also pick up from the store.
- **Delivery charges come from the store's existing delivery settings and zones**, priced by the backend at checkout. The storefront never computes them.
- **Tracking is the order's status history**, updated by the pharmacy in the admin: placed, accepted, packed or ready for pickup, out for delivery, delivered, cancelled. The customer sees each step with its time on the order page, and later by message (SMS or WhatsApp, its own decision).
- **New steps are added to `OrderStatus`** (`OUT_FOR_DELIVERY` and `READY_FOR_PICKUP`). The column stores the enum name, but the PostgreSQL baseline has CHECK constraints that list the allowed names, so migration `V5__order_delivery_steps.sql` recreates them. Every place that switches on the status (admin, emails, storefront labels) must handle the new names.
- **No live map or rider location** in this version.

## Alternatives considered
- **Platform-run delivery or a courier integration:** a better promise of time, but the platform takes on riders, cost and liability, and needs a partner contract first.
- **Live rider location:** needs a rider app or a courier's tracking feed, and location data about riders; not worth it before delivery volume exists.

## Consequences and trade-offs
- Little new infrastructure: mostly admin screens to move an order through its steps, and storefront labels.
- Delivery time depends on each pharmacy; the store pages already show each store's own estimate.
- Follow-up decisions: customer messages on each step; whether to add a courier partner later; whether delivery is offered across a store's whole radius or only its listed zones.

## Implementation notes (plan modules 8.9 and 8.10)
- The allowed moves live in `OrderStatusFlow` (sm-core). `ORDERED` goes to `PROCESSED` or `CANCELED`; `PROCESSED` to `OUT_FOR_DELIVERY`, `READY_FOR_PICKUP` or `CANCELED`; `OUT_FOR_DELIVERY` to `DELIVERED`, back to `PROCESSED` (a failed delivery) or `CANCELED`; `READY_FOR_PICKUP` to `DELIVERED` or `CANCELED`; `DELIVERED` to `REFUNDED`. `REFUNDED` and `CANCELED` are final.
- `OrderService.changeStatus` checks the move, writes a history entry and, for a cancel before delivery, gives the ordered quantities back to stock. `PUT /api/v1/private/orders/{id}/status` and the admin's `POST /api/v1/private/orders/{id}/history` both use it. A move that is not allowed answers 409 with the allowed steps; an unknown status answers 400.
- The customer's order read (`GET /api/v1/auth/orders/{id}`) has `statusHistory` (status and ISO time of each step, oldest first) and `nextStatuses`. Staff notes are not included.

## Implementation notes (plan module 8.11, delivery charge)
- `StoreDeliveryPricing` (sm-core) prices one method for one cart from `StoreDeliveryConfig` and `StoreDeliveryZone`. A store with no delivery settings is not priced: checkout works as before. Pickup is free when `pickupEnabled`. Delivery needs `deliveryEnabled`. When the store lists active zones with a PIN code, the customer's PIN code (spaces and case ignored) must match one, and the zone's charge, minimum and free-above amounts replace the store's where the zone sets them; with no such zones the store's amounts apply everywhere. Below the minimum, delivery is refused; at or above the free-above amount it is free.
- **Radius is not used.** Delivering across a store's whole `deliveryRadiusKm` needs the customer's location on a map, which needs a geocoding service; that waits with the other third-party integrations. Until then a store that wants to limit its area lists zones.
- `GET /api/v1/cart/{code}/delivery?postalCode=` (public, like the cart) answers `configured`, the cart's `subTotal` and an option per method (`DELIVERY`, `PICKUP`) with `available`, a customer `message` when not, `charge`, `displayCharge`, `free`, the minimum and free-above amounts and the estimate in minutes.
- Checkout takes `deliveryMethod` (`DELIVERY` or `PICKUP`; blank means `DELIVERY`) on the v1 order. The postal code is the order's delivery address, else billing. The delivery charge becomes the order's shipping line (module `storedelivery`, no tax on it), so the payment amount must be the cart total plus the charge. The order gets an attribute `deliveryMethod` so the pharmacy knows whether to deliver or hand the order over. A method that cannot be used answers 400 with the customer message. A shipping quote id, when sent, still wins.
- The storefront shows the choice per pharmacy on the checkout page, adds the charge to that order's total, and prices it again just before placing the order.

## Implementation notes (plan module 8.17, delivery settings in the admin)
- `GET`/`PUT /api/v1/private/store/{code}/delivery` read and save a store's `StoreDeliveryConfig` and all its zones, inactive ones included, in one body: `deliveryConfig` and `deliveryZones`. `PUT` replaces the zone list and answers with the saved settings. Superadmins, admins, retail admins and store admins may use it, for their own store only; an unknown store answers 404.
- Checks before anything is saved (400 otherwise): the config is required; amounts are 0 to 9,999,999 with at most 2 decimals; minutes are 0 or more, and the shortest time is not longer than the longest; at most 500 zones; each zone has a name (at most 150 characters) and a PIN code (spaces removed, upper-cased, at most 15 characters), and no PIN code appears twice.
- **Fixed:** saving a store with `deliveryConfig` through the full store update (`PUT /api/v1/private/store/{code}`) a second time failed with 500, because a new config row was added beside the old one. The config is now updated in place (`StoreDeliveryMapping`, shared by both endpoints). A store update without `deliveryConfig` or `deliveryZones` keeps them as they are.
- The admin screen is `store-management/store-delivery` (route `store-delivery/:code`, in the store pages' drop-down menu). An empty amount is sent as "not set", never as 0. The radius is saved but not used for pricing (see module 8.11).
## Implementation notes (audit GAP-03, status e-mails)
- Since 2026-12-23 every successful `OrderService.changeStatus` (admin status change, admin history entry with a new status, or the ERP cancelling an expired order) publishes `OrderStatusChangedEvent`. After the change commits, `OrderStatusEmails` (sm-shop) queues an e-mail to the order's e-mail address in the outbox (channel `SHOP_EMAIL`), which the job worker sends with the store's mail settings and retries when mail is down. A failure to queue is logged and never undoes the status change. A refused move sends nothing.
- The e-mail uses the Shopizer template `email_template_order_status.ftl` and names the new status only (`label.order.<STATUS>`, labels added for `PROCESSED`, `OUT_FOR_DELIVERY`, `READY_FOR_PICKUP`); staff notes stay private, as on the order page. Off when `ORDER_EMAIL_API` is not `true`, like the order confirmation. SMS and WhatsApp remain their own decision. Tests: `OrderStatusEmailIntegrationTest`.

- 2026-12-18: Pramod asked to build delivery ("Do it building delivery") and to keep third party integrations aside. The status stays Proposed until he marks it accepted.
