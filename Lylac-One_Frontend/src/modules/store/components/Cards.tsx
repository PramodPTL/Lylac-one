'use client';
import { SmartImage } from "@/shared/components/SmartImage";
import { motion } from 'framer-motion';
import { Star, Clock, MapPin, Zap, Plus, Minus, Truck, ShieldCheck, Heart, Pill } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { NamedIcon } from "@/shared/components/NamedIcon";
import type { NormalizedStore } from "@/modules/store/services/store.service";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import { availabilityLabel, canAddOneMore, canAddToCart } from "@/modules/cart/lib/canAddToCart";
import { useT } from "@/i18n/LanguageProvider";
import { packLine } from "@/modules/product/lib/productInfo";

// A store as the marketplace lists it. Sample stores (behind the preview flag) carry only some
// of the fields, so every one is optional here.
export type StoreCardStore = Partial<NormalizedStore> & { name: string; logo?: string | null };

// Shows only what the store data carries. Rating, delivery time, discount, minimum order
// and open/closed appear when a value exists; the backend sends none of them today (ADR 0014).
export function StoreCard({ store, onClick }: { store: StoreCardStore; onClick?: () => void }) {
  const t = useT();
  const hasRating = typeof store.rating === 'number';
  const hasMeta = store.distance || store.deliveryTime;
  const hasFooter = typeof store.minOrder === 'number' || typeof store.isOpen === 'boolean' || store.acceptingOrders === false;
  return (
    <motion.button
      whileHover={{ y: -3 }}
      onClick={onClick}
      className="text-left w-full bg-card border border-border rounded-2xl overflow-hidden shadow-soft hover:shadow-card transition group"
    >
      <div className="relative h-32 sm:h-36 overflow-hidden bg-muted">
        {store.image ? (
          <SmartImage src={store.image} alt={store.name} className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-500" sizes="(min-width: 1024px) 25vw, (min-width: 640px) 50vw, 100vw" />
        ) : (
          <div className="w-full h-full flex items-center justify-center text-4xl font-bold text-muted-foreground" aria-hidden>
            {store.logo || (store.name || 'S').charAt(0)}
          </div>
        )}
        <div className="absolute inset-0 bg-linear-to-t from-black/40 to-transparent" />
        <div className="absolute top-2 left-2 flex gap-1.5">
          {store.freeDelivery === true && (
            <Badge className="bg-success text-white border-0 gap-1 shadow-xs">
              <Truck className="w-3 h-3" /> {" "}{t("FREE")}
            </Badge>
          )}
          {store.isOpen === false && <Badge variant="destructive" className="shadow-xs">{t("Closed")}</Badge>}
          {store.isVerified === true && (
            <Badge className="bg-white/95 text-primary border-0 gap-1 shadow-xs">
              <ShieldCheck className="w-3 h-3" /> {" "}{t("Verified")}
            </Badge>
          )}
        </div>
        {store.discount && (
          <div className="absolute bottom-2 right-2 bg-white/95 backdrop-blur-sm px-2 py-0.5 rounded-full text-xs font-bold text-primary shadow-xs">
            {store.discount}
          </div>
        )}
      </div>
      <div className="p-3">
        <div className="flex items-start justify-between gap-2">
          <div className="min-w-0">
            <h3 className="font-semibold text-sm truncate">{store.name}</h3>
            {hasRating ? (
              <div className="flex items-center gap-2 mt-1 text-xs text-muted-foreground">
                <span className="flex items-center gap-0.5 text-success font-medium">
                  <Star className="w-3 h-3 fill-current" /> {store.rating}
                </span>
                {typeof store.reviews === 'number' && (
                  <>
                    <span>•</span>
                    <span>{t("{reviews}+ reviews", { reviews: store.reviews })}</span>
                  </>
                )}
              </div>
            ) : (
              store.address && <div className="mt-1 text-xs text-muted-foreground truncate">{store.address}</div>
            )}
          </div>
        </div>
        {hasMeta && (
          <div className="mt-2 flex items-center justify-between text-xs">
            {store.distance && <span className="flex items-center gap-1 text-muted-foreground"><MapPin className="w-3 h-3" />{store.distance}</span>}
            {store.deliveryTime && <span className="flex items-center gap-1 font-semibold text-primary"><Clock className="w-3 h-3" />{store.deliveryTime}</span>}
          </div>
        )}
        {hasFooter && (
          <div className="mt-2 pt-2 border-t border-border text-xs text-muted-foreground flex items-center justify-between">
            {typeof store.minOrder === 'number' ? <span>{t("Min order ₹{minOrder}", { minOrder: store.minOrder })}</span> : <span />}
            {store.acceptingOrders === false ? (
              <span className="text-destructive font-medium">{t("● Not accepting orders")}</span>
            ) : typeof store.isOpen === 'boolean' ? (
              <span className={store.isOpen ? 'text-success font-medium' : 'text-destructive font-medium'}>
                {t(store.isOpen ? "● Open Now" : "● Closed")}
              </span>
            ) : null}
          </div>
        )}
      </div>
    </motion.button>
  );
}

// What a product card shows: a listed product, or a saved one with its store.
export type CardProduct = Pick<
  NormalizedProduct,
  "id" | "name" | "brand" | "pack" | "image" | "price" | "mrp" | "discount" | "rating" | "reviews" | "rx" | "inStock"
> &
  Partial<Pick<NormalizedProduct, "stock" | "sku">>;

type MedicineCardProps = {
  medicine: CardProduct;
  onAdd?: () => void;
  onClick?: () => void;
  cartQty?: number;
  onInc?: () => void;
  onDec?: () => void;
  layout?: string;
  wishlisted?: boolean;
  onToggleWish?: () => void;
  /** Lists only (storefront plan §8.6, S10): a small text control to compare. */
  onToggleCompare?: () => void;
  compared?: boolean;
  /** Wide screens only: opens the product in a dialog without leaving the list. */
  onQuickView?: () => void;
};

/** "Rx" that a screen reader says as "Prescription needed" (storefront plan §8.6). */
function RxMark({ className }: { className?: string }) {
  const t = useT();
  return (
    <Badge variant="outline" className={className}>
      <span aria-hidden>Rx</span>
      <span className="sr-only">{t("Prescription needed")}</span>
    </Badge>
  );
}

export function MedicineCard({ medicine, onAdd, onClick, cartQty = 0, onInc, onDec, layout = 'grid', wishlisted = false, onToggleWish, onToggleCompare, compared = false, onQuickView }: MedicineCardProps) {
  const t = useT();
  // Out-of-stock products cannot be added, and a line stops at the stock (Phase 1, 1.4).
  const addable = canAddToCart(medicine);
  const canIncrease = canAddOneMore(medicine, cartQty);
  const increaseLabel = canIncrease ? t("Increase quantity") : t("Increase quantity (no more in stock)");
  if (layout === 'row') {
    return (
      <div className="flex gap-3 bg-card border border-border rounded-xl p-3 hover:shadow-soft transition">
        <button aria-label={t("Open {name}", { name: medicine.name })} onClick={onClick} className="shrink-0">
          <div className="w-20 h-20 rounded-lg bg-muted overflow-hidden">
            <SmartImage src={medicine.image} alt={medicine.name} className="w-full h-full object-cover" sizes="80px" />
          </div>
        </button>
        <button type="button" className="flex-1 min-w-0 text-left" onClick={onClick}>
          <div className="flex items-start justify-between gap-2">
            <div className="min-w-0">
              <h4 className="font-semibold text-sm truncate">{medicine.name}</h4>
              <p className="text-xs text-muted-foreground truncate">{[medicine.brand, packLine(medicine, t)].filter(Boolean).join(" • ")}</p>
            </div>
            {medicine.rx && <RxMark className="text-xs px-1.5 py-0 shrink-0" />}
          </div>
          <div className="flex items-center gap-2 mt-1.5">
            <span className="font-bold">₹{medicine.price}</span>
            {medicine.mrp > medicine.price && (
              <>
                <span className="text-xs text-muted-foreground line-through">₹{medicine.mrp}</span>
                <span className="text-xs text-success font-semibold">{t("{discount}% off", { discount: medicine.discount })}</span>
              </>
            )}
          </div>
        </button>
        <div className="flex items-center">
          {cartQty > 0 ? (
            <div className="flex items-center gap-1 bg-primary text-primary-foreground rounded-full">
              <button aria-label={t("Decrease quantity")} onClick={onDec} className="p-1.5 hover:bg-primary/80 rounded-l-full"><Minus className="w-3 h-3" /></button>
              <span className="text-sm font-bold min-w-[20px] text-center" aria-live="polite">{cartQty}</span>
              <button aria-label={increaseLabel} onClick={onInc} disabled={!canIncrease} className="p-1.5 hover:bg-primary/80 rounded-r-full disabled:opacity-50 disabled:cursor-not-allowed"><Plus className="w-3 h-3" /></button>
            </div>
          ) : addable ? (
            <Button onClick={onAdd} variant="outline" size="sm" className="rounded-full border-primary text-primary hover:bg-primary hover:text-primary-foreground">
              {t("ADD")}
            </Button>
          ) : (
            <Button disabled variant="outline" size="sm" className="rounded-full">
              {t(availabilityLabel(medicine).text)}
            </Button>
          )}
        </div>
      </div>
    );
  }
  return (
    <motion.div whileHover={{ y: -2 }} className="relative bg-card border border-border rounded-2xl overflow-hidden shadow-soft hover:shadow-card transition min-w-[170px] w-[170px] sm:w-auto">
      {/* The picture and the text both open the product. Only the text is a tab stop, so a
          keyboard user meets one control per product and the wishlist button is not nested
          inside another control (axe nested-interactive). */}
      <div className="relative">
        <button
          type="button"
          tabIndex={-1}
          aria-hidden="true"
          onClick={onClick}
          className="relative block w-full aspect-square bg-muted overflow-hidden cursor-pointer"
        >
          <SmartImage src={medicine.image} alt={medicine.name} className="w-full h-full object-cover" sizes="(min-width: 1024px) 20vw, (min-width: 640px) 33vw, 50vw" />
          {medicine.discount > 0 && (
            <Badge className="absolute top-2 left-2 bg-secondary text-white border-0 shadow-xs">{t("{discount}% OFF", { discount: medicine.discount })}</Badge>
          )}
          {medicine.rx && <RxMark className="absolute top-2 right-2 bg-card/90 text-xs" />}
        </button>
      </div>
      <button type="button" onClick={onClick} className="block w-full text-left cursor-pointer p-3">
          <h4 className="font-semibold text-sm line-clamp-2">{medicine.name}</h4>
          {medicine.brand && <p className="text-xs text-muted-foreground line-clamp-1">{medicine.brand}</p>}
          {packLine(medicine, t) && <p className="text-xs text-muted-foreground line-clamp-1 mt-0.5">{packLine(medicine, t)}</p>}
          <div className="flex items-center gap-1.5 mt-2">
            <span className="font-bold text-sm">₹{medicine.price}</span>
            {medicine.mrp > medicine.price && (
              <span className="text-xs text-muted-foreground line-through">₹{medicine.mrp}</span>
            )}
          </div>
          {medicine.rating != null && (
            <div className="flex items-center gap-1 mt-1 text-xs text-success font-medium">
              <Star className="w-3 h-3 fill-current" aria-hidden />
              <span className="sr-only">{t("Rated")}</span> {medicine.rating}
              <span>({medicine.reviews}<span className="sr-only"> {t("reviews")}</span>)</span>
            </div>
          )}
          {addable && <p className="mt-1 text-xs text-muted-foreground">{t(availabilityLabel(medicine).text)}</p>}
      </button>
      {/* The wishlist button sits over the picture but comes after the product in the page,
          so the product is the first control a keyboard or screen reader user meets. */}
      {onToggleWish && (
        <div className="pointer-events-none absolute inset-x-0 top-0 aspect-square">
          <button
            type="button"
            onClick={(e) => { e.stopPropagation(); onToggleWish(); }}
            className={`pointer-events-auto absolute bottom-1 right-1 w-11 h-11 rounded-full flex items-center justify-center backdrop-blur-sm transition ${wishlisted ? 'bg-rose-500 text-white' : 'bg-white/90 hover:bg-white text-muted-foreground hover:text-rose-500'}`}
            aria-label={wishlisted ? t("Remove {name} from wishlist", { name: medicine.name }) : t("Save {name} to wishlist", { name: medicine.name })}
            aria-pressed={wishlisted}
          >
            <Heart className={`w-4 h-4 ${wishlisted ? 'fill-current' : ''}`} />
          </button>
        </div>
      )}
      {(onToggleCompare || onQuickView) && (
        <div className="px-3 -mt-1 pb-1 flex items-center justify-between gap-2">
          {onToggleCompare && (
            <button
              type="button"
              onClick={onToggleCompare}
              aria-pressed={compared}
              aria-label={compared ? t("Remove {name} from compare", { name: medicine.name }) : t("Compare {name}", { name: medicine.name })}
              className="min-h-11 text-xs font-semibold underline-offset-2 hover:underline"
            >
              {t(compared ? "In compare" : "Compare")}
            </button>
          )}
          {onQuickView && (
            <button
              type="button"
              onClick={onQuickView}
              aria-label={t("Quick view of {name}", { name: medicine.name })}
              className="hidden lg:inline min-h-11 text-xs font-semibold underline-offset-2 hover:underline"
            >
              {t("Quick view")}
            </button>
          )}
        </div>
      )}
      <div className="px-3 pb-3">
        {cartQty > 0 ? (
          <div className="flex items-center justify-between bg-primary text-primary-foreground rounded-full w-full">
            <button aria-label={t("Decrease quantity")} onClick={onDec} className="h-11 w-11 flex items-center justify-center hover:bg-primary/80 rounded-l-full"><Minus className="w-4 h-4" /></button>
            <span className="text-sm font-bold" aria-live="polite">{cartQty}</span>
            <button aria-label={increaseLabel} onClick={onInc} disabled={!canIncrease} className="h-11 w-11 flex items-center justify-center hover:bg-primary/80 rounded-r-full disabled:opacity-50 disabled:cursor-not-allowed"><Plus className="w-4 h-4" /></button>
          </div>
        ) : addable ? (
          <Button onClick={onAdd} variant="outline" className="w-full h-11 rounded-full border-primary text-primary hover:bg-primary hover:text-primary-foreground font-semibold">
            {t("ADD")}
          </Button>
        ) : (
          <Button disabled variant="outline" className="w-full h-11 rounded-full font-semibold">
            {t(availabilityLabel(medicine).text)}
          </Button>
        )}
      </div>
    </motion.div>
  );
}

export interface CategoryTile {
  name?: string | null;
  icon?: string | null;
  color?: string | null;
}

export function CategoryCard({ category, onClick }: { category: CategoryTile; onClick?: () => void }) {
  return (
    <motion.button whileHover={{ y: -2 }} onClick={onClick} className="flex flex-col items-center gap-2 group">
      <div className={`w-16 h-16 sm:w-20 sm:h-20 rounded-2xl ${category.color} flex items-center justify-center transition group-hover:scale-105 shadow-soft`}>
        <NamedIcon name={category.icon} fallback={Pill} className="w-7 h-7 sm:w-8 sm:h-8" />
      </div>
      <span className="text-xs sm:text-sm font-medium text-center max-w-[80px] leading-tight">{category.name}</span>
    </motion.button>
  );
}

export function HealthConcernCard({ concern, onClick }: { concern: { name: string; emoji?: string }; onClick?: () => void }) {
  return (
    <motion.button whileHover={{ scale: 1.03 }} onClick={onClick} className="bg-linear-to-br from-accent to-white border border-border rounded-2xl p-3 sm:p-4 flex flex-col items-center gap-2 min-w-[110px] hover:shadow-card transition">
      <div className="text-3xl">{concern.emoji}</div>
      <span className="text-xs font-semibold text-center">{concern.name}</span>
    </motion.button>
  );
}

export interface OfferTile {
  title?: string;
  subtitle?: string;
  code?: string;
  bg?: string;
}

export function OfferCard({ offer }: { offer: OfferTile }) {
  const t = useT();
  return (
    <div style={{ background: offer.bg }} className="rounded-2xl p-5 text-white min-w-[260px] w-[260px] shadow-glow">
      <div className="text-xs font-semibold opacity-90 uppercase tracking-wider">{t("Limited Time")}</div>
      <div className="text-2xl font-extrabold mt-1">{offer.title}</div>
      <div className="text-sm opacity-90 mt-0.5">{offer.subtitle}</div>
      <div className="mt-3 inline-flex items-center gap-1 bg-white/20 backdrop-blur-sm px-2.5 py-1 rounded-full text-xs font-bold">
        <Zap className="w-3 h-3" /> {" "}{t("CODE: {code}", { code: offer.code })}
      </div>
    </div>
  );
}
