"use client";

import { MedicineCard } from "./Cards";
import { useStoreShell } from "./StoreShell";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";

// A grid of the store's products, used by the category and search pages.
export function StoreProductGrid({ items }: { items: NormalizedProduct[] }) {
  const { cart, wishlist, toggleWishlist, openMedicine } = useStoreShell();
  return (
    <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
      {items.map((medicine) => (
        <MedicineCard
          key={medicine.id}
          medicine={medicine}
          cartQty={cart.cartQty(medicine.id)}
          onAdd={() => cart.addToCart(medicine, 1)}
          onInc={() => cart.addToCart(medicine, 1)}
          onDec={() => cart.addToCart(medicine, -1)}
          onClick={() => openMedicine(medicine)}
          wishlisted={wishlist.includes(medicine.id)}
          onToggleWish={() => toggleWishlist(medicine.id)}
        />
      ))}
    </div>
  );
}

// Previous and next links for a paged list. Pages are counted from 1 in the address.
export function StorePager({
  page,
  totalPages,
  hrefFor,
}: {
  page: number;
  totalPages: number;
  hrefFor: (page: number) => string;
}) {
  const { theme } = useStoreShell();
  if (totalPages <= 1) return null;
  const link = "px-4 h-10 inline-flex items-center rounded-full border text-sm font-semibold";
  return (
    <nav aria-label="Pages" className="mt-8 flex items-center justify-center gap-3">
      {page > 1 ? (
        <a href={hrefFor(page - 1)} className={link} style={{ borderColor: theme.primary, color: theme.primary }}>
          Previous
        </a>
      ) : null}
      <span className="text-sm text-muted-foreground">
        Page {page} of {totalPages}
      </span>
      {page < totalPages ? (
        <a href={hrefFor(page + 1)} className={link} style={{ borderColor: theme.primary, color: theme.primary }}>
          Next
        </a>
      ) : null}
    </nav>
  );
}
