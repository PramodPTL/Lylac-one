"use client";

// The address book (ADR 0041, customer frontend Phase 3b): up to 10 labelled addresses, one
// default. The default is the address checkout picks first, and the account's own address
// follows it.

import { useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { MapPin, Plus } from "lucide-react";
import { Card } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { isApiError } from "@/lib/api";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { ReadableCustomerAddress } from "@/types/api";
import {
  CUSTOM_LABEL_MAX,
  EMPTY_BOOK_FORM,
  LABELS,
  addressLines,
  bookFormFrom,
  bookPayload,
  labelText,
  validateBookForm,
  type BookErrors,
  type BookForm,
} from "../lib/addressBook";
import {
  MAX_ADDRESSES,
  createAddress,
  deleteAddress,
  editAddress,
  listAddresses,
  makeDefaultAddress,
} from "../services/address.service";
import { useT } from "@/i18n/LanguageProvider";
import { msg } from "@/i18n/translate";

export const ADDRESSES_KEY = ["customer-addresses"] as const;

type Editing = { mode: "add" } | { mode: "edit"; address: ReadableCustomerAddress } | null;

export function AddressBook() {
  const t = useT();
  const { isAuthed } = useAuth();
  const qc = useQueryClient();
  const [editing, setEditing] = useState<Editing>(null);
  const book = useQuery({ queryKey: ADDRESSES_KEY, queryFn: listAddresses, enabled: isAuthed });

  const refresh = async () => {
    await qc.invalidateQueries({ queryKey: ADDRESSES_KEY });
    // the account's own address follows the default
    await qc.invalidateQueries({ queryKey: ["profile"] });
  };
  const remove = useMutation({
    mutationFn: (id: number) => deleteAddress(id),
    onSuccess: async () => {
      await refresh();
      toast.success(t("The address is deleted."));
    },
    onError: (err) => toast.error(isApiError(err) ? err.message : t("Could not delete the address.")),
  });
  const makeDefault = useMutation({
    mutationFn: (id: number) => makeDefaultAddress(id),
    onSuccess: async () => {
      await refresh();
      toast.success(t("That is now your default address."));
    },
    onError: (err) => toast.error(isApiError(err) ? err.message : t("Could not change your default address.")),
  });

  if (!isAuthed) {
    return <Card className="p-5 text-sm text-muted-foreground">{t("Sign in to see and change your addresses.")}</Card>;
  }
  if (book.isLoading) return <Card className="p-5 text-sm text-muted-foreground">{t("Loading your addresses…")}</Card>;
  if (book.isError) {
    return (
      <Card className="p-5 text-sm">
        <p className="text-muted-foreground mb-3">{t("Your addresses could not be loaded.")}</p>
        <Button variant="outline" className="rounded-full" onClick={() => book.refetch()}>{t("Try again")}</Button>
      </Card>
    );
  }
  const addresses = book.data ?? [];
  const full = addresses.length >= MAX_ADDRESSES;

  if (editing) {
    return (
      <AddressForm
        key={editing.mode === "edit" ? editing.address.id : "new"}
        initial={editing.mode === "edit" ? editing.address : null}
        first={addresses.length === 0}
        onCancel={() => setEditing(null)}
        onSaved={async () => {
          await refresh();
          setEditing(null);
        }}
      />
    );
  }

  return (
    <section aria-label={t("Your addresses")} className="space-y-3">
      {addresses.length === 0 ? (
        <Card className="p-5 text-sm text-muted-foreground">
          {t("You have no saved addresses yet. Add one here, or at checkout with your next order.")}
        </Card>
      ) : (
        <ul className="space-y-3">
          {addresses.map((a) => {
            const [line1, line2] = addressLines(a);
            const name = t(labelText(a));
            return (
              <li key={a.id}>
                <Card className="p-4">
                  <div className="flex items-start gap-3">
                    <MapPin className="w-5 h-5 text-primary mt-0.5 shrink-0" aria-hidden />
                    <div className="flex-1 min-w-0">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span className="font-semibold">{name}</span>
                        {a.defaultAddress && <Badge variant="secondary">{t("Default")}</Badge>}
                      </div>
                      <p className="text-sm mt-1">{[a.firstName, a.lastName].filter(Boolean).join(" ")} · {a.phone}</p>
                      <p className="text-sm text-muted-foreground">{line1}</p>
                      <p className="text-sm text-muted-foreground">{line2}</p>
                      <div className="flex gap-2 mt-3 flex-wrap">
                        <Button size="sm" variant="outline" className="rounded-full" aria-label={t("Edit {name}", { name })} onClick={() => setEditing({ mode: "edit", address: a })}>
                          {t("Edit")}
                        </Button>
                        {!a.defaultAddress && (
                          <Button
                            size="sm"
                            variant="outline"
                            className="rounded-full"
                            aria-label={t("Make default {name}", { name })}
                            disabled={makeDefault.isPending}
                            onClick={() => makeDefault.mutate(a.id)}
                          >
                            {t("Make default")}
                          </Button>
                        )}
                        <AlertDialog>
                          <AlertDialogTrigger asChild>
                            <Button size="sm" variant="ghost" className="rounded-full text-red-700 dark:text-red-400" aria-label={t("Delete {name}", { name })} disabled={remove.isPending}>
                              {t("Delete")}
                            </Button>
                          </AlertDialogTrigger>
                          <AlertDialogContent>
                            <AlertDialogHeader>
                              <AlertDialogTitle>{t("Delete {name}?", { name })}</AlertDialogTitle>
                              <AlertDialogDescription>
                                {t(a.defaultAddress && addresses.length > 1 ? "Your most recently changed other address becomes the default. Orders already placed keep their address." : "Orders already placed keep their address.")}
                              </AlertDialogDescription>
                            </AlertDialogHeader>
                            <AlertDialogFooter>
                              <AlertDialogCancel>{t("Keep it")}</AlertDialogCancel>
                              <AlertDialogAction onClick={() => remove.mutate(a.id)}>{t("Delete address")}</AlertDialogAction>
                            </AlertDialogFooter>
                          </AlertDialogContent>
                        </AlertDialog>
                      </div>
                    </div>
                  </div>
                </Card>
              </li>
            );
          })}
        </ul>
      )}
      {full ? (
        <p className="text-sm text-muted-foreground">
          {t("You can keep up to {MAX_ADDRESSES} addresses. Delete one to add another.", { MAX_ADDRESSES })}
        </p>
      ) : (
        <Button className="rounded-full" onClick={() => setEditing({ mode: "add" })}>
          <Plus className="w-4 h-4 mr-1" aria-hidden /> {" "}{t("Add address")}
        </Button>
      )}
    </section>
  );
}

const TEXT_FIELDS: ReadonlyArray<{ name: keyof BookForm; label: string; autoComplete: string; type?: string; optional?: boolean }> = [
  { name: "firstName", label: msg("First name"), autoComplete: "given-name" },
  { name: "lastName", label: msg("Last name"), autoComplete: "family-name", optional: true },
  { name: "phone", label: msg("Phone"), autoComplete: "tel", type: "tel" },
  { name: "addressLine", label: msg("House, street and area"), autoComplete: "street-address" },
  { name: "landmark", label: msg("Landmark"), autoComplete: "off", optional: true },
  { name: "city", label: msg("City"), autoComplete: "address-level2" },
  { name: "stateProvince", label: msg("State"), autoComplete: "address-level1", optional: true },
  { name: "postalCode", label: msg("PIN code"), autoComplete: "postal-code" },
];

export function AddressForm({
  initial,
  first,
  onCancel,
  onSaved,
}: {
  initial: ReadableCustomerAddress | null;
  first: boolean;
  onCancel: () => void;
  onSaved: () => void | Promise<void>;
}) {
  const t = useT();
  const [form, setForm] = useState<BookForm>(() => (initial ? bookFormFrom(initial) : EMPTY_BOOK_FORM));
  const [makeDefault, setMakeDefault] = useState(false);
  const [errors, setErrors] = useState<BookErrors>({});
  const [saving, setSaving] = useState(false);
  const country = initial?.country || "IN";

  const set = (name: keyof BookForm) => (e: React.ChangeEvent<HTMLInputElement>) => {
    const value = e.target.value;
    setForm((current) => ({ ...current, [name]: value }));
    if (errors[name]) setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const save = async (e: FormEvent) => {
    e.preventDefault();
    const found = validateBookForm(form, country, t);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setSaving(true);
    try {
      if (initial) await editAddress(initial.id, bookPayload(form, country));
      else await createAddress(bookPayload(form, country, makeDefault));
      toast.success(initial ? t("The address is saved.") : t("The address is added."));
      await onSaved();
    } catch (err) {
      toast.error(isApiError(err) ? err.message : t("Could not save the address."));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card className="p-5">
      <h2 className="font-semibold mb-3">{initial ? t("Edit {value}", { value: t(labelText(initial)) }) : t("Add an address")}</h2>
      <form onSubmit={save} noValidate className="space-y-3">
        <fieldset>
          <legend className="text-xs font-semibold uppercase text-muted-foreground">{t("Label")}</legend>
          <div className="flex gap-2 mt-1.5" role="radiogroup">
            {LABELS.map((l) => (
              <label
                key={l.value}
                className={`px-4 py-2 rounded-full border text-sm cursor-pointer ${form.label === l.value ? "border-primary bg-primary/10 font-semibold" : "border-border"}`}
              >
                <input
                  type="radio"
                  name="address-label"
                  value={l.value}
                  checked={form.label === l.value}
                  onChange={() => setForm((current) => ({ ...current, label: l.value }))}
                  className="sr-only"
                />
                {t(l.text)}
              </label>
            ))}
          </div>
        </fieldset>
        {form.label === "OTHER" && (
          <TextField
            id="addr-customLabel"
            label={t("Name for this address (optional)")}
            value={form.customLabel}
            onChange={set("customLabel")}
            maxLength={CUSTOM_LABEL_MAX}
            error={errors.customLabel && t(errors.customLabel)}
          />
        )}
        {TEXT_FIELDS.map((field) => (
          <TextField
            key={field.name}
            id={`addr-${field.name}`}
            label={field.optional ? t("{label} (optional)", { label: t(field.label) }) : t(field.label)}
            type={field.type ?? "text"}
            value={form[field.name]}
            onChange={set(field.name)}
            autoComplete={field.autoComplete}
            error={errors[field.name] && t(errors[field.name]!)}
          />
        ))}
        {!initial && !first && (
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" checked={makeDefault} onChange={(e) => setMakeDefault(e.target.checked)} />
            {t("Make this my default address")}
          </label>
        )}
        {!initial && first && (
          <p className="text-xs text-muted-foreground">{t("Your first address becomes your default address.")}</p>
        )}
        <div className="flex gap-2">
          <Button type="submit" className="rounded-full" disabled={saving}>
            {saving ? t("Saving…") : initial ? t("Save address") : t("Add address")}
          </Button>
          <Button type="button" variant="outline" className="rounded-full" onClick={onCancel} disabled={saving}>
            {t("Cancel")}
          </Button>
        </div>
      </form>
    </Card>
  );
}

function TextField({
  id,
  label,
  error,
  ...input
}: { id: string; label: string; error?: string } & React.ComponentProps<typeof Input>) {
  return (
    <div>
      <Label htmlFor={id} className="text-xs font-semibold uppercase text-muted-foreground">{label}</Label>
      <Input
        id={id}
        className="mt-1.5 h-11"
        aria-invalid={!!error}
        aria-describedby={error ? `${id}-error` : undefined}
        {...input}
      />
      {error && <p id={`${id}-error`} className="text-xs text-destructive mt-1">{error}</p>}
    </div>
  );
}
