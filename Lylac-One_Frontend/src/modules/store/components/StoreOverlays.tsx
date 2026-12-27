'use client';

import Link from 'next/link';
import { Home, LayoutGrid, Package, Search, ShoppingCart, User, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { MedicineCard } from './Cards';
import { previewScreensOn } from '@/lib/previewScreens';
import { StoreState } from './StoreState';
import type { NormalizedProduct } from '@/modules/medicine/services/medicine.service';
import type { ProductId } from '@/modules/saved/lib/savedItems';
import type { StoreBrand, StoreInfo, StoreTheme } from '../lib/storeExperience';
import { whatsappHref } from "../lib/typedLink";
import { useT } from "@/i18n/LanguageProvider";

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
  const t = useT();
  if (!query) return null;
  return (
    <div className="container mt-4">
      <div className="flex items-center justify-between mb-3">
        <h2 className="font-bold">
          {t.rich(loading ? 'Searching for "{query}"' : total === 1 ? '{total} result for "{query}"' : '{total} results for "{query}"', {
            total,
            query: <span style={{ color: theme.primary }}>{query}</span>,
          })}
        </h2>
        <div className="flex items-center gap-3">
          {onSeeAll && total > results.length && (
            <button onClick={onSeeAll} className="text-sm font-semibold" style={{ color: theme.primary }}>
              {t("See all {total}", { total })}
            </button>
          )}
          <button onClick={onClear} className="text-sm text-muted-foreground flex items-center gap-1">
            <X className="w-3 h-3" /> {" "}{t("Clear")}
          </button>
        </div>
      </div>
      {failed ? (
        <StoreState kind="error" theme={theme} title={t("Search is not available right now.")} onRetry={onRetry} />
      ) : loading && results.length === 0 ? (
        <StoreState kind="loading" theme={theme} title={t("Searching this store")} />
      ) : results.length === 0 ? (
        <div className="rounded-2xl p-6 text-center" style={{ background: theme.accent }}>
          <Search className="w-8 h-8 mx-auto mb-2" style={{ color: theme.primary }} />
          <p className="font-semibold">{t("No medicine found at {name}.", { name: store.name })}</p>
          <div className="mt-4 flex justify-center gap-2">
            {previewScreensOn() && <Button onClick={onNotify} style={{ background: theme.primary, color: theme.onPrimary }} className="text-white">{t("Notify me")}</Button>}
            <Button variant="outline" onClick={onSearchAll}>{t("Search all pharmacies")}</Button>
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
  store: StoreInfo;
  brand: StoreBrand;
  theme: StoreTheme;
  /** Off on the cart, checkout and product pages, where it would cover the page's own buttons. */
  showBottomBar?: boolean;
}

/**
 * The WhatsApp button. It sits above the phone's bottom bar when that shows (storefront plan §8.2),
 * and in the corner otherwise.
 */
export function StoreFloatingActions({ store, brand, showBottomBar = true }: StoreFloatingActionsProps) {
  const t = useT();
  if (!brand.whatsapp) return null;
  return (
    <a
      href={whatsappHref(brand.whatsapp, store.name)}
      target="_blank"
      rel="noopener noreferrer"
      aria-label={t("Contact store on WhatsApp")}
      className={`fixed ${showBottomBar ? 'bottom-20' : 'bottom-24'} md:bottom-6 right-4 w-12 h-12 rounded-full flex items-center justify-center shadow-glow z-30`}
      style={{ background: '#25D366' }}
    >
      <span className="text-white font-bold text-xs">WA</span>
    </a>
  );
}

interface StoreBottomBarProps {
  store: StoreInfo;
  theme: StoreTheme;
  cartCount: number;
  signedIn: boolean;
  /** Which item is the current page. */
  current: 'home' | 'categories' | 'cart' | 'orders' | 'account' | null;
}

/**
 * The phone's bottom bar on store pages (storefront plan §8.2, decision S3 (a)): Home, Categories,
 * Cart, Orders and Account. It replaces the floating cart bar and is hidden on the cart, checkout
 * and product pages, where those pages' own buttons sit at the bottom.
 */
export function StoreBottomBar({ store, theme, cartCount, signedIn, current }: StoreBottomBarProps) {
  const t = useT();
  const next = `/${store.slug}`;
  const items = [
    { key: 'home', label: t("Home"), href: `/${store.slug}`, icon: Home },
    { key: 'categories', label: t("Categories"), href: `/${store.slug}/categories`, icon: LayoutGrid },
    { key: 'cart', label: t("Cart"), href: `/${store.slug}/cart`, icon: ShoppingCart },
    { key: 'orders', label: t("Orders"), href: signedIn ? '/?view=orders' : `/?view=auth&next=${encodeURIComponent('/?view=orders')}`, icon: Package },
    { key: 'account', label: t("Account"), href: signedIn ? '/?view=profile' : `/?view=auth&next=${encodeURIComponent(next)}`, icon: User },
  ] as const;
  return (
    <>
      {/* room for the bar, so it never covers the end of the page */}
      <div aria-hidden className="h-16 md:hidden" />
      <nav aria-label={t("Store shortcuts")} className="fixed bottom-0 inset-x-0 z-30 md:hidden border-t border-border bg-background/95 backdrop-blur-sm pb-[env(safe-area-inset-bottom)]">
        <ul className="grid grid-cols-5">
          {items.map(({ key, label, href, icon: Icon }) => {
            const active = current === key;
            return (
              <li key={key}>
                <Link
                  href={href}
                  aria-current={active ? 'page' : undefined}
                  aria-label={key === 'cart' && cartCount > 0 ? t(cartCount === 1 ? "Cart, {cartCount} item" : "Cart, {cartCount} items", { cartCount }) : undefined}
                  className="relative flex h-16 flex-col items-center justify-center gap-0.5 text-xs font-medium"
                  style={active ? { color: theme.primary } : undefined}
                >
                  <Icon className="w-5 h-5" aria-hidden />
                  <span>{label}</span>
                  {key === 'cart' && cartCount > 0 && (
                    <span
                      aria-hidden
                      className="absolute top-1.5 left-1/2 ml-1.5 min-w-5 h-5 rounded-full px-1 text-xs font-bold flex items-center justify-center"
                      style={{ background: theme.secondary, color: theme.onSecondary }}
                    >
                      {cartCount}
                    </span>
                  )}
                </Link>
              </li>
            );
          })}
        </ul>
      </nav>
    </>
  );
}
