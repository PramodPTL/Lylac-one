"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { CheckCircle2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { storePaths } from "@/lib/storeSlug";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { updateAddress } from "@/modules/auth/services/auth.service";
import { cart as cartEngine } from "@/modules/cart/hooks/useCart";
import { errorMessage, totalLines } from "@/modules/cart/lib/cartEngine";
import {
  EMPTY_FORM,
  checkoutAddress,
  checkoutPayload,
  formFromProfile,
  offeredMethods,
  paymentLabel,
  validateCheckout,
  type CheckoutForm,
} from "@/modules/order/lib/checkout";
import { checkoutCart, listPaymentMethods } from "@/modules/order/services/order.service";
import { useStoreShell } from "./StoreShell";
import { StoreState } from "./StoreState";

type Placed = { id: number; method: string; total: string | null; authed: boolean; email: string };

const FIELDS: { name: keyof CheckoutForm; label: string; type?: string; autoComplete: string; wide?: boolean }[] = [
  { name: "firstName", label: "First name", autoComplete: "given-name" },
  { name: "lastName", label: "Last name", autoComplete: "family-name" },
  { name: "phone", label: "Phone", type: "tel", autoComplete: "tel" },
  { name: "address", label: "Delivery address", autoComplete: "street-address", wide: true },
  { name: "city", label: "City", autoComplete: "address-level2" },
  { name: "stateProvince", label: "State", autoComplete: "address-level1" },
  { name: "postalCode", label: "PIN code", autoComplete: "postal-code" },
];

// The store's checkout (plan module 5.3): the payment methods the store turned on, the
// customer's address, and the backend's own total. The order is placed on the backend cart.
export function StoreCheckoutPage() {
  const router = useRouter();
  const { store, theme, cart } = useStoreShell();
  const state = cart.state;
  const { isAuthed, profile } = useAuth();
  // What the customer typed, over their saved address when signed in.
  const [edits, setEdits] = useState<Partial<CheckoutForm>>({});
  const form: CheckoutForm = { ...(profile ? formFromProfile(profile) : EMPTY_FORM), ...edits };
  const [errors, setErrors] = useState<Partial<Record<keyof CheckoutForm, string>>>({});
  const [methodCode, setMethodCode] = useState<string | null>(null);
  const [placing, setPlacing] = useState(false);
  const [failure, setFailure] = useState<string | null>(null);
  const [placed, setPlaced] = useState<Placed | null>(null);

  const methods = useQuery({
    queryKey: ["payment-methods", store.code],
    queryFn: () => listPaymentMethods(store.code),
    staleTime: 60_000,
  });
  const offered = offeredMethods(methods.data);
  const method = offered.find((item) => item.code === methodCode) || offered[0] || null;

  if (placed) {
    return (
      <main className="container py-12 max-w-xl text-center">
        <CheckCircle2 className="w-14 h-14 mx-auto mb-4" style={{ color: theme.primary }} />
        <h1 className="text-2xl md:text-3xl font-extrabold">Order placed</h1>
        <p className="mt-2 text-muted-foreground">
          {store.name} has your order #{placed.id}
          {placed.total ? ` for ${placed.total}` : ""}. You pay by {placed.method.toLowerCase()}.
        </p>
        {!placed.authed && placed.email && (
          <p className="mt-1 text-sm text-muted-foreground">The confirmation goes to {placed.email}.</p>
        )}
        <div className="mt-6 flex justify-center gap-3">
          {placed.authed && (
            <Button asChild className="text-white" style={{ background: theme.primary }}>
              <Link href={`/?view=tracking&id=${placed.id}&store=${encodeURIComponent(store.code)}`}>View order</Link>
            </Button>
          )}
          <Button variant="outline" onClick={() => router.push(storePaths.home(store.slug))}>
            Continue shopping
          </Button>
        </div>
      </main>
    );
  }

  if (!state.ready) {
    return (
      <main className="container py-8">
        <StoreState kind="loading" theme={theme} title="Loading your cart" />
      </main>
    );
  }

  const ownCart = !state.store || state.store.code === store.code;
  if (!ownCart || state.lines.length === 0) {
    return (
      <main className="container py-8 max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">Checkout</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title={ownCart ? "Your cart is empty." : `Your cart has items from ${state.store?.name || "another pharmacy"}.`}
          detail={`Add items from ${store.name} to check out here.`}
          action={{ label: "Open your cart", onClick: () => router.push(storePaths.cart(store.slug)) }}
        />
      </main>
    );
  }

  if (store.acceptingOrders === false) {
    return (
      <main className="container py-8 max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">Checkout</h1>
        <StoreState kind="empty" theme={theme} title={`${store.name} is not taking orders right now.`} />
      </main>
    );
  }

  const set = (name: keyof CheckoutForm) => (event: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    const value = event.target.value;
    setEdits((current) => ({ ...current, [name]: value }));
    if (errors[name]) setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const placeOrder = async (event: React.FormEvent) => {
    event.preventDefault();
    setFailure(null);
    const found = validateCheckout(form, !isAuthed);
    setErrors(found);
    if (Object.keys(found).length > 0 || !method) return;
    setPlacing(true);
    try {
      // The amount sent must be the backend's current total, so read the cart again first.
      await cartEngine.load();
      const current = cartEngine.getState();
      if (!current.code || current.lines.length === 0) throw new Error("Your cart is empty.");
      const country = store.raw?.address?.country || "IN";
      const currency = store.currency || "INR";
      if (isAuthed) {
        const address = checkoutAddress(form, country);
        await updateAddress({ billing: address, delivery: address });
      }
      const confirmation = await checkoutCart({
        code: current.code,
        authed: isAuthed,
        store: store.code,
        payload: checkoutPayload({ form, method, total: current.total, currency, country, guest: !isAuthed }),
      });
      const label = paymentLabel(method).label;
      setPlaced({
        id: Number(confirmation.id),
        method: label,
        total: confirmation.total?.grandTotal || current.displayTotal,
        authed: isAuthed,
        email: form.email.trim(),
      });
      cartEngine.reset();
    } catch (error) {
      setFailure(errorMessage(error, "The order could not be placed. Please try again."));
    } finally {
      setPlacing(false);
    }
  };

  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-6">Checkout</h1>
      <form className="grid gap-6 lg:grid-cols-[1fr_360px]" onSubmit={placeOrder} noValidate>
        <div className="space-y-6">
          <section className="rounded-2xl border bg-card p-5" aria-labelledby="checkout-contact">
            <h2 id="checkout-contact" className="font-bold mb-4">
              Delivery details
            </h2>
            {!isAuthed && (
              <p className="text-sm text-muted-foreground mb-4">
                Checking out as a guest.{" "}
                <Link href="/?view=auth" className="font-semibold" style={{ color: theme.primary }}>
                  Sign in
                </Link>{" "}
                to use your saved address and see the order later.
              </p>
            )}
            <div className="grid gap-4 sm:grid-cols-2">
              {!isAuthed && (
                <Field
                  name="email"
                  label="Email"
                  type="email"
                  autoComplete="email"
                  wide
                  value={form.email}
                  error={errors.email}
                  onChange={set("email")}
                />
              )}
              {FIELDS.map((field) => (
                <Field
                  key={field.name}
                  {...field}
                  value={form[field.name]}
                  error={errors[field.name]}
                  onChange={set(field.name)}
                />
              ))}
              <div className="sm:col-span-2">
                <label htmlFor="checkout-notes" className="text-sm font-medium">
                  Note for the pharmacy (optional)
                </label>
                <Textarea id="checkout-notes" value={form.notes} onChange={set("notes")} maxLength={500} className="mt-1" />
              </div>
            </div>
          </section>

          <fieldset className="rounded-2xl border bg-card p-5">
            <legend className="font-bold px-1">Payment</legend>
            {methods.isLoading ? (
              <p className="text-sm text-muted-foreground">Loading payment methods…</p>
            ) : methods.isError ? (
              <StoreState
                kind="error"
                theme={theme}
                title="Payment methods could not be loaded."
                onRetry={() => methods.refetch()}
              />
            ) : offered.length === 0 ? (
              <p className="text-sm" role="alert">
                {store.name} has not set up a payment method for online orders yet. Please contact the pharmacy.
              </p>
            ) : (
              <div className="space-y-3 mt-2">
                {offered.map((item) => {
                  const { label, detail } = paymentLabel(item);
                  return (
                    <label key={item.code} className="flex gap-3 rounded-xl border p-3 cursor-pointer">
                      <input
                        type="radio"
                        name="payment"
                        value={item.code}
                        checked={method?.code === item.code}
                        onChange={() => setMethodCode(item.code)}
                      />
                      <span>
                        <span className="font-semibold block">{label}</span>
                        {detail && <span className="text-sm text-muted-foreground">{detail}</span>}
                      </span>
                    </label>
                  );
                })}
              </div>
            )}
          </fieldset>
        </div>

        <aside className="rounded-2xl border bg-card p-5 h-fit space-y-4">
          <h2 className="font-bold">Order summary</h2>
          <ul className="space-y-2 text-sm">
            {state.lines.map((line) => (
              <li key={line.id} className="flex justify-between gap-3">
                <span className="truncate">
                  {line.name} × {line.quantity}
                </span>
                <span className="whitespace-nowrap">{line.displaySubTotal || line.subTotal.toFixed(2)}</span>
              </li>
            ))}
          </ul>
          <dl className="space-y-2 text-sm border-t pt-3">
            {totalLines(state, store.currency).map((line) => (
              <div key={line.code} className={`flex justify-between ${line.grand ? "text-base font-bold" : ""}`}>
                <dt>{line.label}</dt>
                <dd>{line.amount}</dd>
              </div>
            ))}
          </dl>
          {failure && (
            <p className="text-sm text-destructive" role="alert">
              {failure}
            </p>
          )}
          <Button
            type="submit"
            className="w-full text-white"
            style={{ background: theme.primary }}
            disabled={placing || !method}
          >
            {placing ? "Placing your order…" : "Place order"}
          </Button>
          <Link href={storePaths.cart(store.slug)} className="block text-center text-sm text-muted-foreground">
            Back to cart
          </Link>
        </aside>
      </form>
    </main>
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
          {error}
        </p>
      )}
    </div>
  );
}
