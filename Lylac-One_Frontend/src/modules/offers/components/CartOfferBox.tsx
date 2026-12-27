"use client";

import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Tag, X } from "lucide-react";
import { cart as cartEngine } from "@/modules/cart/hooks/useCart";
import { errorMessage, formatMoney, type StoreCart } from "@/modules/cart/lib/cartEngine";
import { useStoreOffers } from "../hooks/useOffers";
import { NOT_ON_PRESCRIPTION, errorCodeOf, offerProblem } from "../lib/offerText";
import { OfferCard } from "./OfferCard";
import { track } from "@/modules/analytics/lib/events";
import { useT } from "@/i18n/LanguageProvider";

/**
 * A pharmacy's offer in its cart group (storefront plan §8.8): the applied code with its saving and
 * Remove, or why it gives nothing now; otherwise a code box and the store's live offers with Apply.
 * Nothing shows while offers are switched off (ADR 0044).
 */
export function CartOfferBox({ cart, accent }: { cart: StoreCart; accent?: string }) {
  const t = useT();
  const { enabled, offers } = useStoreOffers(cart.store.code);
  const [code, setCode] = useState("");
  const [problem, setProblem] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const currency = cart.store.currency || null;
  if (!enabled) return null;

  const apply = async (value: string) => {
    setBusy(true);
    setProblem(null);
    try {
      await cartEngine.applyPromo(cart.store.code, value);
      track(cart.store.code, "OFFER_APPLIED", value.trim().toUpperCase());
      setCode("");
      toast.success(t("Code {value} applied", { value: value.trim().toUpperCase() }));
    } catch (error) {
      const reason = errorCodeOf(error);
      setProblem(reason ? offerProblem({ errorCode: reason, message: errorMessage(error, "") }, currency, t)
        : t(errorMessage(error, t("This code could not be applied."))));
    } finally {
      setBusy(false);
    }
  };
  const remove = async () => {
    setBusy(true);
    try {
      await cartEngine.removePromo(cart.store.code);
    } catch (error) {
      toast.error(t(errorMessage(error, t("The code could not be removed."))));
    } finally {
      setBusy(false);
    }
  };
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (code.trim()) apply(code);
  };

  const offer = cart.offer;
  if (cart.promoCode && offer) {
    return (
      <div className="rounded-xl border p-3 text-sm" role="status" aria-label={t("Offer on this cart")}>
        <div className="flex items-center gap-2">
          <Tag className="w-4 h-4 shrink-0" aria-hidden style={accent ? { color: accent } : undefined} />
          <p className="flex-1">
            <span className="font-mono font-bold">{offer.code || cart.promoCode}</span>
            {offer.valid && offer.discount != null && <> {t("saves you {amount}", { amount: formatMoney(offer.discount, currency) })}</>}
          </p>
          <button type="button" onClick={remove} disabled={busy} className="inline-flex h-11 items-center gap-1 px-2 font-semibold hover:underline"
            aria-label={t("Remove code {code}", { code: offer.code || cart.promoCode })}>
            <X className="w-4 h-4" aria-hidden /> {" "}{t("Remove")}
          </button>
        </div>
        {!offer.valid && (
          <p className="mt-1 text-destructive">
            {t("{value} The total above is without it.", { value: offerProblem(offer, currency, t) })}
          </p>
        )}
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <form onSubmit={submit} className="flex gap-2" aria-label={t("Offer code")}>
        <label htmlFor={`code-${cart.store.code}`} className="sr-only">{t("Offer code for {name}", { name: cart.store.name || cart.store.code })}</label>
        <input
          id={`code-${cart.store.code}`}
          value={code}
          onChange={(event) => setCode(event.target.value)}
          placeholder={t("Offer code")}
          autoComplete="off"
          maxLength={20}
          className="h-11 flex-1 min-w-0 rounded-lg border bg-background px-3 uppercase"
          aria-describedby={problem ? `code-problem-${cart.store.code}` : undefined}
        />
        <button type="submit" disabled={busy || !code.trim()} className="h-11 rounded-lg px-4 font-semibold border disabled:opacity-60">
          {t("Apply")}
        </button>
      </form>
      {problem && (
        <p id={`code-problem-${cart.store.code}`} className="text-sm text-destructive" role="alert">{problem}</p>
      )}
      {offers.length > 0 && (
        <details className="text-sm">
          <summary className="cursor-pointer font-semibold py-2">{t("Offers at {name} ({count})", { name: cart.store.name || t("this pharmacy"), count: offers.length })}</summary>
          <div className="grid gap-3 pt-2">
            {offers.map((item) => (
              <OfferCard key={item.code} offer={item} currency={currency} onApply={apply} applying={busy} accent={accent} />
            ))}
          </div>
        </details>
      )}
      {offers.length === 0 && <p className="sr-only">{t(NOT_ON_PRESCRIPTION)}</p>}
    </div>
  );
}

/** The applied code and its saving, one line, for the mini-cart and checkout. */
export function AppliedOffer({ cart, removable = false }: { cart: StoreCart; removable?: boolean }) {
  const t = useT();
  const offer = cart.offer;
  if (!cart.promoCode || !offer) return null;
  const currency = cart.store.currency || null;
  return (
    <div className="text-sm rounded-lg bg-muted px-3 py-2" role="status">
      <p className="flex items-center gap-2">
        <Tag className="w-4 h-4 shrink-0" aria-hidden />
        <span className="flex-1">
          {t.rich(offer.valid && offer.discount != null ? "Code {code}: you save {amount}" : "Code {code}", {
            code: <span className="font-mono font-bold">{offer.code || cart.promoCode}</span>,
            amount: formatMoney(offer.discount ?? 0, currency),
          })}
        </span>
        {removable && (
          <button type="button" className="inline-flex h-11 items-center px-2 font-semibold hover:underline"
            aria-label={t("Remove code {code}", { code: offer.code || cart.promoCode })}
            onClick={() => cartEngine.removePromo(cart.store.code).catch((error) => toast.error(t(errorMessage(error, t("The code could not be removed.")))))}>
            {t("Remove")}
          </button>
        )}
      </p>
      {!offer.valid && <p className="mt-1 text-destructive">{t("{value} The total is without it.", { value: offerProblem(offer, currency, t) })}</p>}
    </div>
  );
}
