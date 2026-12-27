"use client";

import { useRef, useState, useEffect } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { scrollBehavior } from "@/lib/motion";
import { MedicineCard } from "@/modules/store/components/Cards";
import { useStoreShell } from "@/modules/store/components/StoreShell";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import { useT } from "@/i18n/LanguageProvider";

/**
 * A row of product cards (storefront plan §8.1): a side scroll on phones with part of the next card
 * showing, 4 across on tablets and 5 on desktops, with arrows when there are more.
 */
export function ProductCarousel({ items, label }: { items: NormalizedProduct[]; label: string }) {
  const t = useT();
  const { cart, wishlist, toggleWishlist, openMedicine } = useStoreShell();
  const track = useRef<HTMLDivElement>(null);
  const [canBack, setCanBack] = useState(false);
  const [canForward, setCanForward] = useState(false);

  const measure = () => {
    const element = track.current;
    if (!element) return;
    setCanBack(element.scrollLeft > 4);
    setCanForward(element.scrollLeft + element.clientWidth < element.scrollWidth - 4);
  };
  useEffect(measure, [items.length]);

  const move = (direction: 1 | -1) => {
    const element = track.current;
    if (!element) return;
    element.scrollBy({ left: direction * element.clientWidth * 0.9, behavior: scrollBehavior() });
  };

  return (
    <div className="relative">
      <div
        ref={track}
        onScroll={measure}
        role="list"
        aria-label={label}
        className="flex gap-3 overflow-x-auto snap-x snap-mandatory no-scrollbar pb-2"
      >
        {items.map((medicine) => (
          <div
            key={medicine.id}
            role="listitem"
            className="snap-start shrink-0 basis-[42%] sm:basis-[30%] md:basis-[calc((100%-2.25rem)/4)] lg:basis-[calc((100%-3rem)/5)]"
          >
            <MedicineCard
              medicine={medicine}
              cartQty={cart.cartQty(medicine.id)}
              onAdd={() => cart.addToCart(medicine, 1)}
              onInc={() => cart.addToCart(medicine, 1)}
              onDec={() => cart.addToCart(medicine, -1)}
              onClick={() => openMedicine(medicine)}
              wishlisted={wishlist.includes(medicine.id)}
              onToggleWish={() => toggleWishlist(medicine.id)}
            />
          </div>
        ))}
      </div>
      {canBack && (
        <button
          type="button"
          onClick={() => move(-1)}
          aria-label={t("Show earlier products in {label}", { label })}
          className="hidden lg:inline-flex absolute -left-4 top-1/3 h-11 w-11 items-center justify-center rounded-full border border-border bg-background shadow"
        >
          <ChevronLeft className="w-5 h-5" />
        </button>
      )}
      {canForward && (
        <button
          type="button"
          onClick={() => move(1)}
          aria-label={t("Show more products in {label}", { label })}
          className="hidden lg:inline-flex absolute -right-4 top-1/3 h-11 w-11 items-center justify-center rounded-full border border-border bg-background shadow"
        >
          <ChevronRight className="w-5 h-5" />
        </button>
      )}
    </div>
  );
}
