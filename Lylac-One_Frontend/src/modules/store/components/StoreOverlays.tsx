'use client';

import { Search, ShoppingCart, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { MedicineCard } from './Cards';
import { previewScreensOn } from '@/lib/previewScreens';
import { StoreState } from './StoreState';
import type { NormalizedProduct } from '@/modules/medicine/services/medicine.service';
import type { ProductId } from '@/modules/saved/lib/savedItems';
import type { StoreBrand, StoreInfo, StoreTheme } from '../lib/storeExperience';
import { whatsappHref } from "../lib/typedLink";

interface StoreSearchResultsProps {
  query: string;
  results: NormalizedProduct[];
  total?: number;
  loading?: boolean;
  failed?: boolean;
  onRetry?: () => void;
  store: StoreInfo;
  theme: StoreTheme;
  cartQty: (id: ProductId) => number;
  onAddToCart: (medicine: NormalizedProduct, delta: number) => void;
  onOpenMedicine: (medicine: NormalizedProduct) => void;
  wishlist: ProductId[];
  onToggleWishlist: (id: ProductId) => void;
  onClear: () => void;
  onSeeAll?: () => void;
  onSearchAll: () => void;
  onNotify: () => void;
}

// Results of the store's server search (plan module 4.5). The header search shows the first
// matches here; "See all" opens the store's search page with every page of results.
export function StoreSearchResults({ query, results, total = results.length, loading = false, failed = false, onRetry, store, theme, cartQty, onAddToCart, onOpenMedicine, wishlist, onToggleWishlist, onClear, onSeeAll, onSearchAll, onNotify }: StoreSearchResultsProps) {
  if (!query) return null;
  return (
    <div className="container mt-4">
      <div className="flex items-center justify-between mb-3">
        <h2 className="font-bold">
          {loading ? 'Searching' : `${total} ${total === 1 ? 'result' : 'results'}`} for &quot;<span style={{ color: theme.primary }}>{query}</span>&quot;
        </h2>
        <div className="flex items-center gap-3">
          {onSeeAll && total > results.length && (
            <button onClick={onSeeAll} className="text-sm font-semibold" style={{ color: theme.primary }}>
              See all {total}
            </button>
          )}
          <button onClick={onClear} className="text-sm text-muted-foreground flex items-center gap-1">
            <X className="w-3 h-3" /> Clear
          </button>
        </div>
      </div>
      {failed ? (
        <StoreState kind="error" theme={theme} title="Search is not available right now." onRetry={onRetry} />
      ) : loading && results.length === 0 ? (
        <StoreState kind="loading" theme={theme} title="Searching this store" />
      ) : results.length === 0 ? (
        <div className="rounded-2xl p-6 text-center" style={{ background: theme.accent }}>
          <Search className="w-8 h-8 mx-auto mb-2" style={{ color: theme.primary }} />
          <p className="font-semibold">No medicine found at {store.name}.</p>
          <div className="mt-4 flex justify-center gap-2">
            {previewScreensOn() && <Button onClick={onNotify} style={{ background: theme.primary, color: theme.onPrimary }} className="text-white">Notify me</Button>}
            <Button variant="outline" onClick={onSearchAll}>Search all pharmacies</Button>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
          {results.map((medicine) => (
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
      )}
    </div>
  );
}

interface StoreFloatingActionsProps {
  /** Off on the cart and checkout pages, where the bar would cover the form. */
  showCartBar?: boolean;
  store: StoreInfo;
  brand: StoreBrand;
  theme: StoreTheme;
  cartCount: number;
  onOpenCart: () => void;
}

export function StoreFloatingActions({ store, brand, theme, cartCount, onOpenCart, showCartBar = true }: StoreFloatingActionsProps) {
  return <>{showCartBar && cartCount > 0 && <><div aria-hidden className="h-20 md:hidden" /><div className="fixed bottom-4 inset-x-4 md:hidden z-30"><button onClick={onOpenCart} className="w-full text-white rounded-full h-12 shadow-glow flex items-center justify-between px-5 font-semibold" style={{ background: theme.primary, color: theme.onPrimary }}><span className="flex min-w-0 items-center gap-2"><ShoppingCart className="w-4 h-4 shrink-0" /><span className="truncate">{cartCount} {cartCount === 1 ? 'item' : 'items'} · {store.name}</span></span><span className="shrink-0">View cart →</span></button></div></>}{brand.whatsapp && <a href={whatsappHref(brand.whatsapp, store.name)} target="_blank" rel="noopener noreferrer" aria-label="Contact store on WhatsApp" className="fixed bottom-20 md:bottom-6 right-4 w-12 h-12 rounded-full flex items-center justify-center shadow-glow z-30" style={{ background: '#25D366' }}><span className="text-white font-bold text-xs">WA</span></a>}</>;
}
