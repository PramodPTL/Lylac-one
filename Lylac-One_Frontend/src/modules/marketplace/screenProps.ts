// What the marketplace app (src/app/page.tsx) hands to its screens (plan module 7.6).
import type { Navigate } from "@/lib/appNav";
import type { CartViewItem } from "@/modules/cart/lib/cartEngine";
import type { ProductId } from "@/modules/saved/lib/savedItems";

export type { Navigate };

/** A product a marketplace screen can put in a cart: a listed product or a cart line. */
export interface MarketplaceItem {
  id: ProductId;
  name?: string | null;
  sku?: string | null;
  isLive?: boolean;
  /** The store it was listed from; else the store the visitor came from. */
  storeCode?: string | null;
  storeName?: string | null;
}

export type AddToCart = (medicine: MarketplaceItem, delta: number) => void;

/** A product, or its id, with the store it came from where known. */
export type SavedProductInput = ProductId | { id?: ProductId | null; storeCode?: string | null };

export interface ScreenProps {
  cart: CartViewItem[];
  onAddToCart: AddToCart;
  onNavigate: Navigate;
  onBack: () => void;
  onOpenMedicine: (id: ProductId, storeCode?: string | null) => void;
  onOpenStore: (idOrSlug: string) => void;
  wishlist: ProductId[];
  toggleWishlist: (product: SavedProductInput) => void;
}
