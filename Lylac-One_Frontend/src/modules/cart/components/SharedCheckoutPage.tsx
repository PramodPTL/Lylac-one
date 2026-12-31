"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { keepPreviousData, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, CheckCircle2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { createAddress, listAddresses } from "@/modules/customer/services/address.service";
import { addressLines, bookPayloadFromCheckout, checkoutFormFrom, labelText } from "@/modules/customer/lib/addressBook";
import { ADDRESSES_KEY } from "@/modules/customer/components/AddressBook";
import {
  EMPTY_FORM,
  checkoutPayload,
  formFromProfile,
  offeredMethods,
  paymentLabel,
  validateCheckout,
  type CheckoutForm,
  type PaymentMethod,
} from "@/modules/order/lib/checkout";
import { checkoutSummary, orderErrorMessage, placeStoreOrders, type StoreOrderResult } from "@/modules/order/lib/splitCheckout";
import { deliveryOptionLabel, linesWithDelivery, pickDelivery } from "@/modules/order/lib/delivery";
import { checkoutCart, getDeliveryOptions, listPaymentMethods } from "@/modules/order/services/order.service";
import { getStore } from "@/modules/store/services/store.service";
import { StoreState } from "@/modules/store/components/StoreState";
import { recordGuestOrder } from "@/modules/shop-history/lib/track";
import { cart as cartEngine, useCart } from "../hooks/useCart";
import { errorMessage, filledCarts, formatMoney, groupTotal, storeCartLines, totalLines } from "../lib/cartEngine";
import { AppliedOffer } from "@/modules/offers/components/CartOfferBox";
import { offerProblem } from "@/modules/offers/lib/offerText";
import { DEFAULT_THEME, type CartTheme } from "./SharedCartPage";
import { appViewUrl } from "@/lib/appNav";
import { useT } from "@/i18n/LanguageProvider";
import { soldAsText } from "@/modules/product/lib/productInfo";
import { msg } from "@/i18n/translate";

const FIELDS: { name: keyof CheckoutForm; label: string; type?: string; autoComplete: string; wide?: boolean }[] = [
  { name: "firstName", label: msg("First name"), autoComplete: "given-name" },
  { name: "lastName", label: msg("Last name"), autoComplete: "family-name" },
  { name: "phone", label: msg("Phone"), type: "tel", autoComplete: "tel" },
  { name: "address", label: msg("Delivery address"), autoComplete: "street-address", wide: true },
  { name: "city", label: msg("City"), autoComplete: "address-level2" },
  { name: "stateProvince", label: msg("State"), autoComplete: "address-level1" },
  { name: "postalCode", label: msg("PIN code"), autoComplete: "postal-code" },
];

// Checkout for the shared cart (plan modules 5.3 and 6.3, ADR 0018): one delivery form, one
// payment choice per pharmacy from that store's own methods, and one order per pharmacy,
// each for the total the backend works out for that store's cart. A store with delivery settings
// also offers delivery or pickup, and its charge is added to that order (ADR 0020).
export function SharedCheckoutPage({
  theme = DEFAULT_THEME,
  cartHref,
  continueHref,
}: {
  theme?: CartTheme;
  cartHref: string;
  continueHref: string;
}) {
  const t = useT();
  const router = useRouter();
  const pathname = usePathname();
  const state = useCart();
  const { isAuthed, profile } = useAuth();
  const qc = useQueryClient();
  const [edits, setEdits] = useState<Partial<CheckoutForm>>({});
  // Signed in: the saved addresses (ADR 0041). The default is picked first; "new" types one in,
  // which is added to the book when the order is placed. The account's own address is never
  // overwritten at checkout.
  const book = useQuery({ queryKey: ADDRESSES_KEY, queryFn: listAddresses, enabled: isAuthed });
  const saved = isAuthed ? book.data ?? [] : [];
  const [picked, setPicked] = useState<number | "new" | null>(null);
  const choice: number | "new" =
    picked !== null && (picked === "new" || saved.some((a) => a.id === picked))
      ? picked
      : saved.find((a) => a.defaultAddress)?.id ?? saved[0]?.id ?? "new";
  const savedAddress = choice === "new" ? null : saved.find((a) => a.id === choice) ?? null;
  const typedBase: CheckoutForm = !profile
    ? EMPTY_FORM
    : saved.length > 0
      ? { ...EMPTY_FORM, firstName: profile.firstName || "", lastName: profile.lastName || "", email: profile.emailAddress || "" }
      : formFromProfile(profile);
  const typed: CheckoutForm = { ...typedBase, ...edits };
  const form: CheckoutForm = savedAddress ? checkoutFormFrom(savedAddress, typed) : typed;
  const [errors, setErrors] = useState<Partial<Record<keyof CheckoutForm, string>>>({});
  const [chosen, setChosen] = useState<Record<string, string>>({});
  const [chosenDelivery, setChosenDelivery] = useState<Record<string, string>>({});
  const [placing, setPlacing] = useState(false);
  const [failure, setFailure] = useState<string | null>(null);
  const [results, setResults] = useState<StoreOrderResult[] | null>(null);
  const [email, setEmail] = useState("");
  // One submit at a time, even when the button is pressed twice before the page redraws (§8.9).
  const submitting = useRef(false);
  // After a refused submit, the first field with an error takes the focus (§8.9).
  const [focusError, setFocusError] = useState(0);
  const formRef = useRef<HTMLFormElement | null>(null);
  useEffect(() => {
    if (!focusError) return;
    formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
  }, [focusError]);

  const carts = filledCarts(state);
  const codes = carts.map((cart) => cart.store.code);
  const stores = useQueries({
    queries: codes.map((code) => ({ queryKey: ["store", code], queryFn: () => getStore(code), staleTime: 5 * 60_000 })),
  });
  // Delivery is priced for the PIN code, so wait until one is typed rather than asking on each key.
  const typedPin = form.postalCode.trim();
  const pin = typedPin.length >= 4 ? typedPin : "";
  const deliveries = useQueries({
    queries: carts.map((cart) => ({
      queryKey: ["delivery-options", cart.code, cart.store.code, pin, cart.total],
      queryFn: () => getDeliveryOptions({ code: cart.code, store: cart.store.code, postalCode: pin }),
      placeholderData: keepPreviousData,
      staleTime: 30_000,
    })),
  });
  const methods = useQueries({
    queries: codes.map((code) => ({
      queryKey: ["payment-methods", code],
      queryFn: () => listPaymentMethods(code),
      staleTime: 60_000,
    })),
  });

  if (results) {
    const authed = isAuthed;
    return (
      <main className="container py-12 max-w-xl">
        <div className="text-center">
          <CheckCircle2 className="w-14 h-14 mx-auto mb-4" style={{ color: theme.primary }} />
          <CheckoutSteps current="done" />
          <h1 className="text-2xl md:text-3xl font-extrabold">{checkoutSummary(results, t)}</h1>
          {!authed && email && results.some((result) => result.ok) && (
            <p className="mt-1 text-sm text-muted-foreground">{t("Each pharmacy sends its confirmation to {email}.", { email })}</p>
          )}
        </div>
        <ul className="mt-6 space-y-3">
          {results.map((result) => (
            <li key={result.store.code} className="rounded-2xl border bg-card p-4">
              <p className="font-semibold">{result.store.name || result.store.code}</p>
              {result.ok ? (
                <p className="text-sm text-muted-foreground">
                  {t("Order #{orderId}", { orderId: result.orderId })}
                  {result.total ? t(" for {total}", { total: result.total }) : ""}{t(". You pay {method}.", { method: result.method })}{" "}
                  {authed && (
                    <Link
                      className="font-semibold"
                      style={{ color: theme.primary }}
                      href={appViewUrl("tracking", result.orderId, { store: result.store.code })}
                    >
                      {t("View order")}
                    </Link>
                  )}
                </p>
              ) : (
                <p className="text-sm text-destructive">
                  {t("Not placed: {error} These items are still in your cart.", { error: result.error })}
                </p>
              )}
            </li>
          ))}
        </ul>
        <div className="mt-6 flex justify-center gap-3">
          {results.some((result) => !result.ok) && (
            <Button asChild className="text-white" style={{ background: theme.primary, color: theme.onPrimary }}>
              <Link href={cartHref}>{t("Back to cart")}</Link>
            </Button>
          )}
          <Button variant="outline" onClick={() => router.push(continueHref)}>
            {t("Continue shopping")}
          </Button>
        </div>
      </main>
    );
  }

  if (!state.ready) {
    return (
      <main className="container py-8">
        <StoreState kind="loading" theme={theme} title={t("Loading your cart")} />
      </main>
    );
  }

  if (carts.length === 0) {
    return (
      <main className="container py-8 max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">{t("Checkout")}</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title={t("Your cart is empty.")}
          action={{ label: t("Continue shopping"), onClick: () => router.push(continueHref) }}
        />
      </main>
    );
  }

  const groups = carts.map((cart, index) => {
    const store = stores[index]?.data || null;
    const offered = offeredMethods(methods[index]?.data);
    const method: PaymentMethod | null =
      offered.find((item) => item.code === chosen[cart.store.code]) || offered[0] || null;
    const deliveryOptions = deliveries[index]?.data;
    return {
      cart,
      store,
      offered,
      method,
      deliveryOptions,
      delivery: pickDelivery(deliveryOptions, chosenDelivery[cart.store.code]),
      loading: !!(stores[index]?.isLoading || methods[index]?.isLoading || deliveries[index]?.isLoading),
      failed: !!(stores[index]?.isError || methods[index]?.isError || deliveries[index]?.isError),
      closed: store?.acceptingOrders === false,
    };
  });
  const blocked = groups.filter(
    (group) => group.closed || (!group.loading && !group.failed && (!group.method || !!group.delivery.problem)),
  );
  const loading = groups.some((group) => group.loading);
  const failed = groups.some((group) => group.failed);

  const set = (name: keyof CheckoutForm) => (event: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    const value = event.target.value;
    setEdits((current) => ({ ...current, [name]: value }));
    if (errors[name]) setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const placeOrders = async (event: React.FormEvent) => {
    event.preventDefault();
    setFailure(null);
    // A saved address was checked when it was saved; only a typed one is checked here.
    if (submitting.current) return;
    const found = savedAddress ? {} : validateCheckout(form, !isAuthed);
    setErrors(found);
    if (Object.keys(found).length > 0) setFocusError((count) => count + 1);
    if (Object.keys(found).length > 0 || blocked.length > 0 || loading || failed || (isAuthed && book.isLoading)) return;
    submitting.current = true;
    setPlacing(true);
    try {
      // Each amount must be the backend's current total, so read every cart again first.
      await cartEngine.load();
      const current = filledCarts(cartEngine.getState());
      if (current.length === 0) throw new Error(t("Your cart is empty."));
      // An offer code that stopped working (ended, used up, minimum no longer met) must come off
      // first: the order summary shows why and the total without it (storefront plan §8.8).
      const stale = current.find((cart) => cart.promoCode && cart.offer && !cart.offer.valid);
      if (stale) {
        throw new Error(
          t("{problem} Remove the code {code} to order at the total shown.", {
            problem: offerProblem(stale.offer!, stale.store.currency, t),
            code: stale.promoCode,
          }),
        );
      }
      const byCode = new Map(groups.map((group) => [group.cart.store.code, group]));
      const countryOf = (code: string) => byCode.get(code)?.store?.raw?.address?.country || "IN";
      let deliveryAddressId: number | null = savedAddress?.id ?? null;
      const placed = await placeStoreOrders({
        carts: current,
        before:
          isAuthed && !savedAddress
            ? async () => {
                // A typed address goes into the address book first; the orders name it.
                const created = await createAddress(bookPayloadFromCheckout(form, countryOf(current[0].store.code)));
                deliveryAddressId = created.id;
                setPicked(created.id);
                setEdits({});
                await qc.invalidateQueries({ queryKey: ADDRESSES_KEY });
              }
            : undefined,
        place: async (cart) => {
          const group = byCode.get(cart.store.code);
          if (!group?.method) throw new Error(t("Choose how to pay this pharmacy."));
          // Price delivery again for the cart as it is now; the amount must include the charge.
          let delivery = group.delivery;
          if (group.deliveryOptions?.configured) {
            delivery = pickDelivery(
              await getDeliveryOptions({ code: cart.code, store: cart.store.code, postalCode: form.postalCode }),
              group.delivery.method,
            );
            if (delivery.problem) throw new Error(t(delivery.problem));
            if (delivery.method !== group.delivery.method) {
              throw new Error(t("Delivery for this order has changed. Check how you get it and try again."));
            }
          }
          const confirmation = await checkoutCart({
            code: cart.code,
            authed: isAuthed,
            store: cart.store.code,
            payload: checkoutPayload({
              form,
              method: group.method,
              total: cart.total + delivery.charge,
              deliveryMethod: delivery.method,
              currency: group.store?.currency || cart.store.currency || "INR",
              country: countryOf(cart.store.code),
              guest: !isAuthed,
              deliveryAddressId,
            }),
          });
          cartEngine.forget(cart.store.code);
          recordGuestOrder(isAuthed, cart.store.code);
          return {
            orderId: Number(confirmation.id),
            total: confirmation.total?.grandTotal || cart.displayTotal,
            method: t(paymentLabel(group.method).pay),
          };
        },
        describeError: (error) => t(orderErrorMessage(error)),
      });
      setEmail(form.email.trim());
      setResults(placed);
    } catch (error) {
      setFailure(t(errorMessage(error, t("Your orders could not be placed. Please try again."))));
    } finally {
      submitting.current = false;
      setPlacing(false);
    }
  };

  const currency = carts[0].store.currency || groups[0]?.store?.currency || null;
  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">{t("Checkout")}</h1>
      {carts.length > 1 && (
        <p className="text-sm text-muted-foreground mb-6">
          {t("Your cart has items from {count} pharmacies, so you place {count} orders, one with each.", { count: carts.length })}
        </p>
      )}
      <CheckoutSteps current="details" />
      <p className="sr-only" role="status">
        {Object.values(errors).filter(Boolean).length > 0
          ? t(Object.values(errors).filter(Boolean).length === 1 ? "{count} field needs your attention." : "{count} fields need your attention.", { count: Object.values(errors).filter(Boolean).length })
          : ""}
      </p>
      <form ref={formRef} className="grid gap-6 lg:grid-cols-[1fr_380px] mt-4" onSubmit={placeOrders} noValidate>
        <div className="space-y-6">
          <section className="rounded-2xl border bg-card p-5" aria-labelledby="checkout-contact">
            <h2 id="checkout-contact" className="font-bold mb-4">
              {t("Delivery details")}
            </h2>
            {!isAuthed && (
              <p className="text-sm text-muted-foreground mb-4">
                {t.rich("Checking out as a guest. {signIn} to use your saved address and see your orders later.", {
                  signIn: (
                    <Link href={`/?view=auth&next=${encodeURIComponent(pathname || "/checkout")}`} className="font-semibold" style={{ color: theme.primary }}>
                      {t("Sign in")}
                    </Link>
                  ),
                })}
              </p>
            )}
            {isAuthed && saved.length > 0 && (
              <fieldset className="mb-4">
                <legend className="text-sm font-medium mb-2">{t("Deliver to")}</legend>
                <div className="space-y-2">
                  {saved.map((address) => {
                    const [line1, line2] = addressLines(address);
                    return (
                      <label key={address.id} className="flex gap-3 rounded-xl border p-3 cursor-pointer">
                        <input
                          type="radio"
                          name="delivery-address"
                          value={address.id}
                          checked={choice === address.id}
                          onChange={() => {
                            setPicked(address.id);
                            setErrors({});
                          }}
                        />
                        <span className="text-sm">
                          <span className="font-semibold block">
                            {address.defaultAddress ? t("{value} (default)", { value: t(labelText(address)) }) : t(labelText(address))}
                          </span>
                          <span className="block">{[address.firstName, address.lastName].filter(Boolean).join(" ")} · {address.phone}</span>
                          <span className="block text-muted-foreground">{line1}</span>
                          <span className="block text-muted-foreground">{line2}</span>
                        </span>
                      </label>
                    );
                  })}
                  <label className="flex gap-3 rounded-xl border p-3 cursor-pointer">
                    <input
                      type="radio"
                      name="delivery-address"
                      value="new"
                      checked={choice === "new"}
                      onChange={() => setPicked("new")}
                    />
                    <span className="text-sm font-semibold">{t("Use a new address")}</span>
                  </label>
                </div>
              </fieldset>
            )}
            {isAuthed && choice === "new" && (
              <p className="text-sm text-muted-foreground mb-4">
                {t(saved.length === 0 ? "This address is saved as your default address when you place the order." : "This address is added to your addresses when you place the order.")}
              </p>
            )}
            <div className="grid gap-4 sm:grid-cols-2">
              {!isAuthed && (
                <Field name="email" label={t("Email")} type="email" autoComplete="email" wide value={form.email} error={errors.email} onChange={set("email")} />
              )}
              {!savedAddress &&
                FIELDS.map((field) => (
                  <Field key={field.name} {...field} label={t(field.label)} value={form[field.name]} error={errors[field.name]} onChange={set(field.name)} />
                ))}
              <div className="sm:col-span-2">
                <label htmlFor="checkout-notes" className="text-sm font-medium">
                  {t(carts.length > 1 ? "Note for the pharmacies (optional)" : "Note for the pharmacy (optional)")}
                </label>
                <Textarea id="checkout-notes" value={form.notes} onChange={set("notes")} maxLength={500} className="mt-1" />
              </div>
            </div>
          </section>

          {groups.map((group) => {
            const name = group.cart.store.name || group.store?.name || group.cart.store.code;
            const options = group.deliveryOptions?.configured ? group.deliveryOptions.options : [];
            if (options.length === 0) return null;
            return (
              <fieldset key={`delivery-${group.cart.store.code}`} className="rounded-2xl border bg-card p-5">
                <legend className="font-bold px-1">{t("Get it from {name}", { name })}</legend>
                {!pin && (
                  <p className="text-sm text-muted-foreground mt-1">{t("Enter your PIN code above to see delivery for your area.")}</p>
                )}
                {group.delivery.problem && (
                  <p className="text-sm text-destructive mt-2" role="alert">
                    {t("{problem} Remove its items from your cart to check out the rest.", { problem: t(group.delivery.problem) })}
                  </p>
                )}
                <div className="space-y-3 mt-2">
                  {options.map((option) => {
                    const { label, detail } = deliveryOptionLabel(option, t);
                    return (
                      <label
                        key={option.method}
                        className={`flex gap-3 rounded-xl border p-3 ${option.available ? "cursor-pointer" : "opacity-70"}`}
                      >
                        <input
                          type="radio"
                          name={`delivery-${group.cart.store.code}`}
                          value={option.method}
                          disabled={!option.available}
                          checked={group.delivery.method === option.method}
                          onChange={() => setChosenDelivery((current) => ({ ...current, [group.cart.store.code]: option.method }))}
                        />
                        <span>
                          <span className="font-semibold block">{label}</span>
                          <span className="text-sm text-muted-foreground">{detail}</span>
                        </span>
                      </label>
                    );
                  })}
                </div>
              </fieldset>
            );
          })}

          {groups.map((group) => {
            const name = group.cart.store.name || group.store?.name || group.cart.store.code;
            return (
              <fieldset key={group.cart.store.code} className="rounded-2xl border bg-card p-5">
                <legend className="font-bold px-1">{t("Pay {name}", { name })}</legend>
                {group.loading ? (
                  <p className="text-sm text-muted-foreground">{t("Loading payment methods…")}</p>
                ) : group.failed ? (
                  <StoreState kind="error" theme={theme} title={t("{name}'s payment methods could not be loaded.", { name })} />
                ) : group.closed ? (
                  <p className="text-sm text-destructive" role="alert">
                    {t("{name} is not taking orders right now. Remove its items from your cart to check out the rest.", { name })}
                  </p>
                ) : group.offered.length === 0 ? (
                  <p className="text-sm" role="alert">
                    {t("{name} has not set up a payment method for online orders yet. Remove its items from your cart to check out the rest.", { name })}
                  </p>
                ) : (
                  <div className="space-y-3 mt-2">
                    {group.offered.map((item) => {
                      const { label, detail } = paymentLabel(item);
                      return (
                        <label key={item.code} className="flex gap-3 rounded-xl border p-3 cursor-pointer">
                          <input
                            type="radio"
                            name={`payment-${group.cart.store.code}`}
                            value={item.code}
                            checked={group.method?.code === item.code}
                            onChange={() => setChosen((current) => ({ ...current, [group.cart.store.code]: item.code }))}
                          />
                          <span>
                            <span className="font-semibold block">{t(label)}</span>
                            {detail && <span className="text-sm text-muted-foreground">{t(detail)}</span>}
                          </span>
                        </label>
                      );
                    })}
                  </div>
                )}
              </fieldset>
            );
          })}
        </div>

        <aside className="rounded-2xl border bg-card p-5 h-fit space-y-4">
          <h2 className="font-bold">{t("Order summary")}</h2>
          {groups.map(({ cart, delivery }) => (
            <div key={cart.store.code} className="space-y-2">
              {carts.length > 1 && <p className="text-sm font-semibold">{cart.store.name || cart.store.code}</p>}
              <ul className="space-y-1 text-sm">
                {storeCartLines(state, cart).map((line) => (
                  <li key={line.id} className="flex justify-between gap-3">
                    <span className="truncate">
                      {line.name} × {line.quantity}
                      {soldAsText(line.soldAs, t) && <span className="text-muted-foreground"> ({soldAsText(line.soldAs, t)})</span>}
                    </span>
                    <span className="whitespace-nowrap">{line.displaySubTotal || formatMoney(line.subTotal, cart.store.currency)}</span>
                  </li>
                ))}
              </ul>
              <AppliedOffer cart={cart} removable />
              <dl className="space-y-1 text-sm border-t pt-2">
                {linesWithDelivery(totalLines(cart, cart.store.currency, t), delivery, cart.total, (value) =>
                  formatMoney(value, cart.store.currency), t,
                ).map((line) => (
                  <div key={line.code} className={`flex justify-between ${line.grand ? "font-semibold" : ""}`}>
                    <dt>{line.label}</dt>
                    <dd>{line.amount}</dd>
                  </div>
                ))}
              </dl>
            </div>
          ))}
          {carts.length > 1 && (
            <div className="flex justify-between border-t pt-3 text-base font-bold">
              <span>{t("Total for {count} orders", { count: carts.length })}</span>
              <span>{formatMoney(groupTotal(state) + groups.reduce((sum, group) => sum + group.delivery.charge, 0), currency)}</span>
            </div>
          )}
          {failure && (
            <p className="text-sm text-destructive flex gap-2" role="alert">
              <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" /> {failure}
            </p>
          )}
          <Button
            type="submit"
            className="w-full text-white"
            style={{ background: theme.primary, color: theme.onPrimary }}
            disabled={placing || loading || failed || blocked.length > 0}
          >
            {placing ? t("Placing your orders…") : carts.length > 1 ? t("Place {count} orders", { count: carts.length }) : t("Place order")}
          </Button>
          <Link href={cartHref} className="block text-center text-sm text-muted-foreground">
            {t("Back to cart")}
          </Link>
        </aside>
      </form>
    </main>
  );
}

const CHECKOUT_STEPS = { cart: msg("Cart"), details: msg("Details"), place: msg("Place order"), done: msg("Done") };

/** Where the shopper is: Cart, Details, Place order, Done (storefront plan §8.9). */
function CheckoutSteps({ current }: { current: keyof typeof CHECKOUT_STEPS }) {
  const t = useT();
  const at = Object.keys(CHECKOUT_STEPS).indexOf(current);
  return (
    <ol aria-label={t("Checkout progress")} className="my-3 flex flex-wrap justify-center sm:justify-start gap-x-2 gap-y-1 text-xs text-muted-foreground">
      {Object.values(CHECKOUT_STEPS).map((step, index) => (
        <li key={step} aria-current={index === at ? "step" : undefined} className={index === at ? "font-bold text-foreground" : undefined}>
          {index > 0 && <span aria-hidden>› </span>}
          {t(step)}
          {index < at && <span className="sr-only"> {t("(done)")}</span>}
        </li>
      ))}
    </ol>
  );
}

function Field({
  name,
  label,
  type = "text",
  autoComplete,
  wide,
  value,
  error,
  onChange,
}: {
  name: string;
  label: string;
  type?: string;
  autoComplete: string;
  wide?: boolean;
  value: string;
  error?: string;
  onChange: (event: React.ChangeEvent<HTMLInputElement>) => void;
}) {
  const t = useT();
  const id = `checkout-${name}`;
  return (
    <div className={wide ? "sm:col-span-2" : undefined}>
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <Input
        id={id}
        name={name}
        type={type}
        autoComplete={autoComplete}
        value={value}
        onChange={onChange}
        aria-invalid={!!error}
        aria-describedby={error ? `${id}-error` : undefined}
        className="mt-1"
      />
      {error && (
        <p id={`${id}-error`} className="text-xs text-destructive mt-1">
          {t(error)}
        </p>
      )}
    </div>
  );
}
