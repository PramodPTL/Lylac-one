"use client";

// Pieces shared by the home page sections, moved from StoreCatalogSections.tsx unchanged.

import { MedicineCard } from "@/modules/store/components/Cards";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import type { ProductId } from "@/modules/saved/lib/savedItems";
import type { StoreTheme } from "../lib/storeExperience";

// What every product row needs to draw cards and act on them.
export interface ProductHandlers {
  theme: StoreTheme;
  cartQty: (id: ProductId) => number;
  onOpenMedicine: (medicine: NormalizedProduct) => void;
  onAddToCart: (medicine: NormalizedProduct, delta: number) => void;
  wishlist: ProductId[];
  onToggleWishlist: (id: ProductId) => void;
}

interface ProductSectionProps extends ProductHandlers {
  id?: string;
  title: string;
  subtitle?: string;
  items: NormalizedProduct[];
}

export function ProductSection({ id, title, subtitle, items, ...props }: ProductSectionProps) {
  if (!items.length) return null;
  return (
    <section id={id} className="container mt-12">
      <SectionTitle theme={props.theme} title={title} subtitle={subtitle} />
      <ProductRow
        items={items}
        {...productProps(
          props.theme,
          props.cartQty,
          props.onOpenMedicine,
          props.onAddToCart,
          props.wishlist,
          props.onToggleWishlist,
        )}
      />
    </section>
  );
}
function productProps(
  theme: ProductHandlers["theme"],
  cartQty: ProductHandlers["cartQty"],
  onOpenMedicine: ProductHandlers["onOpenMedicine"],
  onAddToCart: ProductHandlers["onAddToCart"],
  wishlist: ProductHandlers["wishlist"],
  onToggleWishlist: ProductHandlers["onToggleWishlist"],
): ProductHandlers {
  return {
    theme,
    cartQty,
    onOpenMedicine,
    onAddToCart,
    wishlist,
    onToggleWishlist,
  };
}
function ProductRow({
  items,
  cartQty,
  onOpenMedicine,
  onAddToCart,
  wishlist,
  onToggleWishlist,
}: ProductHandlers & { items: NormalizedProduct[] }) {
  return (
    <>
      <div className="hidden md:grid md:grid-cols-4 lg:grid-cols-5 gap-3">
        {items.map((medicine) => (
          <MedicineCard
            key={medicine.id}
            medicine={medicine}
            cartQty={cartQty(medicine.id)}
            onAdd={() => onAddToCart(medicine, 1)}
            onInc={() => onAddToCart(medicine, 1)}
            onDec={() => onAddToCart(medicine, -1)}
            onClick={() => onOpenMedicine(medicine)}
            wishlisted={wishlist.includes(medicine.id)}
            onToggleWish={() => onToggleWishlist(medicine.id)}
          />
        ))}
      </div>
      <div className="md:hidden flex gap-3 overflow-x-auto no-scrollbar pb-2">
        {items.map((medicine) => (
          <MedicineCard
            key={medicine.id}
            medicine={medicine}
            cartQty={cartQty(medicine.id)}
            onAdd={() => onAddToCart(medicine, 1)}
            onInc={() => onAddToCart(medicine, 1)}
            onDec={() => onAddToCart(medicine, -1)}
            onClick={() => onOpenMedicine(medicine)}
            wishlisted={wishlist.includes(medicine.id)}
            onToggleWish={() => onToggleWishlist(medicine.id)}
          />
        ))}
      </div>
    </>
  );
}
export function SectionTitle({
  title,
  subtitle,
  theme,
  small = false,
}: {
  title?: string;
  subtitle?: string;
  theme: StoreTheme;
  small?: boolean;
}) {
  return (
    <div className="mb-4">
      <h2
        className={`${small ? "text-lg md:text-xl" : "text-xl md:text-2xl"} font-extrabold tracking-tight`}
        style={{ color: theme.dark || "inherit" }}
      >
        {title}
      </h2>
      {subtitle && (
        <p className="text-sm text-muted-foreground mt-0.5">{subtitle}</p>
      )}
    </div>
  );
}
