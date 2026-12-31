"use client";

import { useRef, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { isApiError } from "@/lib/api";
import { useBrandT } from "@/modules/brand/i18n/BrandTextsProvider";
import { brandMsg } from "@/modules/brand/i18n/brandTexts";
import { requestDemo, type BestTime, type DemoRequest } from "../services/lead.service";
import { isPhone, sendProblem } from "../lib/publicForm";
import { FormField, fieldProps } from "./FormField";
import { HiddenField } from "./HiddenField";

const EMPTY: DemoRequest = { name: "", pharmacyName: "", city: "", phone: "", bestTime: "ANY", website: "" };
const TIMES: { value: BestTime; label: string }[] = [
  { value: "ANY", label: brandMsg("Any time") },
  { value: "MORNING", label: brandMsg("Morning") },
  { value: "AFTERNOON", label: brandMsg("Afternoon") },
  { value: "EVENING", label: brandMsg("Evening") },
];

type Errors = Partial<Record<keyof DemoRequest, string>>;

export function demoRequestErrors(form: DemoRequest): Errors {
  const errors: Errors = {};
  if (!form.name.trim()) errors.name = brandMsg("Enter your name.");
  if (!form.pharmacyName.trim()) errors.pharmacyName = brandMsg("Enter the name of your pharmacy.");
  if (!form.city.trim()) errors.city = brandMsg("Enter your city or town.");
  if (!isPhone(form.phone)) errors.phone = brandMsg("Enter a 10-digit phone number.");
  return errors;
}

/** Name, pharmacy, city, phone and the best time to call. Nothing else (brand site plan 3.4). */
export function DemoRequestForm() {
  const b = useBrandT();
  const [form, setForm] = useState(EMPTY);
  const [errors, setErrors] = useState<Errors>({});
  const [problem, setProblem] = useState("");
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);

  const set = (key: keyof DemoRequest) => (event: { target: { value: string } }) => {
    setForm((now) => ({ ...now, [key]: event.target.value }));
    setErrors((now) => ({ ...now, [key]: undefined }));
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (sending) return;
    const found = demoRequestErrors(form);
    setErrors(found);
    setProblem("");
    if (Object.keys(found).length > 0) {
      requestAnimationFrame(() => formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
      return;
    }
    setSending(true);
    try {
      await requestDemo(form);
      setSent(true);
    } catch (error) {
      setProblem(sendProblem(isApiError(error) ? error : null));
    } finally {
      setSending(false);
    }
  };

  if (sent) {
    return (
      <div role="status" className="rounded-2xl border bg-card p-6">
        <h3 className="text-xl font-bold">{b("Thank you. We have your request.")}</h3>
        <p className="mt-2 text-muted-foreground">{b("We will call you on {phone} to fix a time for the demo.", { phone: form.phone.trim() })}</p>
      </div>
    );
  }

  return (
    <form ref={formRef} noValidate onSubmit={submit} aria-label={b("Request a demo")} className="relative space-y-5 rounded-2xl border bg-card p-6">
      <FormField id="demo-name" label={b("Your name")} error={errors.name && b(errors.name)}>
        <input {...fieldProps("demo-name", errors.name)} autoComplete="name" maxLength={120} value={form.name} onChange={set("name")} />
      </FormField>
      <FormField id="demo-pharmacy" label={b("Pharmacy name")} error={errors.pharmacyName && b(errors.pharmacyName)}>
        <input {...fieldProps("demo-pharmacy", errors.pharmacyName)} autoComplete="organization" maxLength={160} value={form.pharmacyName} onChange={set("pharmacyName")} />
      </FormField>
      <FormField id="demo-city" label={b("City or town")} error={errors.city && b(errors.city)}>
        <input {...fieldProps("demo-city", errors.city)} autoComplete="address-level2" maxLength={80} value={form.city} onChange={set("city")} />
      </FormField>
      <FormField id="demo-phone" label={b("Phone number")} error={errors.phone && b(errors.phone)}>
        <input {...fieldProps("demo-phone", errors.phone)} type="tel" inputMode="tel" autoComplete="tel" maxLength={20} value={form.phone} onChange={set("phone")} />
      </FormField>
      <FormField id="demo-time" label={b("Best time to call")}>
        <select {...fieldProps("demo-time")} value={form.bestTime} onChange={set("bestTime")}>
          {TIMES.map((time) => <option key={time.value} value={time.value}>{b(time.label)}</option>)}
        </select>
      </FormField>
      <HiddenField value={form.website} onChange={(website) => setForm((now) => ({ ...now, website }))} />
      {problem && <p role="alert" className="text-sm font-medium text-destructive">{b(problem)}</p>}
      <Button type="submit" disabled={sending} className="h-12 w-full rounded-full text-base">
        {b(sending ? "Sending…" : "Request a demo")}
      </Button>
      <p className="text-sm text-muted-foreground">{b("We use these details only to call you about Lylac-One.")}</p>
    </form>
  );
}
