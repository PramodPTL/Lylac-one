# 0020. Pharmacies deliver their own orders; customers follow the order by status, not live location

- **Status:** Proposed
- **Date:** 2026-12-18
- **Decided by:**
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

## History
- 2026-12-18: Pramod asked to build delivery ("Do it building delivery") and to keep third party integrations aside. The status stays Proposed until he marks it accepted.
