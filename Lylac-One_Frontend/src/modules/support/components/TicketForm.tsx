"use client";

import { useRef, useState, type FormEvent } from "react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { isApiError } from "@/lib/api";
import { useBrandT } from "@/modules/brand/i18n/BrandTextsProvider";
import { brandMsg } from "@/modules/brand/i18n/brandTexts";
import { helpTopic } from "@/modules/brand/content/help/articles";
import { helpHref } from "@/modules/brand/lib/helpPaths";
import { isPhone, sendProblem } from "../lib/publicForm";
import { asksForOrder, topicsFor, TICKET_TOPICS, type TicketStart } from "../lib/ticketTopics";
import { sendTicket, type Audience, type TicketDraft } from "../services/support.service";
import { FormField, fieldProps } from "./FormField";
import { HiddenField } from "./HiddenField";

type Errors = Partial<Record<keyof TicketDraft, string>>;

export function ticketErrors(draft: TicketDraft): Errors {
  const errors: Errors = {};
  if (!draft.topic) errors.topic = brandMsg("Choose what it is about.");
  if (!draft.name.trim()) errors.name = brandMsg("Enter your name.");
  if (!isPhone(draft.phone)) errors.phone = brandMsg("Enter a 10-digit phone number.");
  if (draft.email.trim() && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(draft.email.trim())) errors.email = brandMsg("Enter a full email address, or leave it empty.");
  if (!draft.message.trim()) errors.message = brandMsg("Write what happened.");
  return errors;
}

const AUDIENCES: { value: Audience; label: string }[] = [
  { value: "CUSTOMER", label: brandMsg("I am a customer") },
  { value: "PHARMACY", label: brandMsg("I run a pharmacy") },
];

/** Who, what about, matching help first, then the ticket. The number shows at once (module 4.4). */
export function TicketForm({ start = {} }: { start?: TicketStart }) {
  const b = useBrandT();
  const [draft, setDraft] = useState<TicketDraft>({
    audience: "CUSTOMER", topic: start.topic ?? "", name: "", phone: "", email: "",
    pharmacyName: start.pharmacyName ?? "", orderNumber: start.orderNumber ?? "", message: "", website: "",
  });
  const [errors, setErrors] = useState<Errors>({});
  const [problem, setProblem] = useState("");
  const [sending, setSending] = useState(false);
  const [number, setNumber] = useState("");
  const formRef = useRef<HTMLFormElement>(null);

  const change = (key: keyof TicketDraft, value: string) => {
    setDraft((now) => ({ ...now, [key]: value }));
    setErrors((now) => ({ ...now, [key]: undefined }));
  };
  const set = (key: keyof TicketDraft) => (event: { target: { value: string } }) => change(key, event.target.value);

  const chooseAudience = (audience: Audience) =>
    setDraft((now) => ({ ...now, audience, topic: topicsFor(audience).some((topic) => topic.value === now.topic) ? now.topic : "" }));

  const withOrder = asksForOrder(draft.audience, draft.topic);
  const help = helpTopic(TICKET_TOPICS.find((topic) => topic.value === draft.topic)?.help ?? "");

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (sending) return;
    const found = ticketErrors(draft);
    setErrors(found);
    setProblem("");
    if (Object.keys(found).length > 0) {
      requestAnimationFrame(() => formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
      return;
    }
    setSending(true);
    try {
      setNumber(await sendTicket(withOrder ? draft : { ...draft, orderNumber: "", pharmacyName: draft.audience === "PHARMACY" ? draft.pharmacyName : "" }));
    } catch (error) {
      setProblem(sendProblem(isApiError(error) ? error : null));
    } finally {
      setSending(false);
    }
  };

  if (number) {
    return (
      <div role="status" className="rounded-2xl border bg-card p-6">
        <h3 className="text-xl font-bold">{b("We have your question")}</h3>
        <p className="mt-3">{b("Your ticket number is")}</p>
        <p className="mt-1 text-2xl font-extrabold tracking-wide">{number}</p>
        <p className="mt-3 text-muted-foreground">
          {b("Write it down. With this number and your phone number you can see our answer on this page. We do not send it by email.")}
        </p>
      </div>
    );
  }

  return (
    <form ref={formRef} noValidate onSubmit={submit} aria-label={b("Send us your question")} className="relative space-y-5 rounded-2xl border bg-card p-6">
      <fieldset>
        <legend className="text-sm font-medium">{b("Who are you?")}</legend>
        <div className="mt-2 flex flex-wrap gap-x-6 gap-y-2">
          {AUDIENCES.map((choice) => (
            <label key={choice.value} className="flex min-h-11 items-center gap-2">
              <input type="radio" name="audience" checked={draft.audience === choice.value} onChange={() => chooseAudience(choice.value)} className="h-5 w-5 accent-primary" />
              {b(choice.label)}
            </label>
          ))}
        </div>
      </fieldset>
      <FormField id="ticket-topic" label={b("What is it about?")} error={errors.topic && b(errors.topic)}>
        <select {...fieldProps("ticket-topic", errors.topic)} value={draft.topic} onChange={set("topic")}>
          <option value="">{b("Choose a topic")}</option>
          {topicsFor(draft.audience).map((topic) => <option key={topic.value} value={topic.value}>{b(topic.label)}</option>)}
        </select>
      </FormField>
      {help && (
        <div className="rounded-xl bg-accent p-4">
          <p className="font-semibold">{b("These answers may help you now")}</p>
          <ul className="mt-2">
            {[...help.articles].sort((a, b) => Number(!!b.popular) - Number(!!a.popular)).slice(0, 4).map((article) => (
              <li key={article.slug}>
                <Link href={helpHref(help.slug, article.slug)} target="_blank" className="block py-1 underline underline-offset-4">
                  {b(article.title)}<span className="sr-only"> ({b("opens in a new tab")})</span>
                </Link>
              </li>
            ))}
          </ul>
        </div>
      )}
      <FormField id="ticket-name" label={b("Your name")} error={errors.name && b(errors.name)}>
        <input {...fieldProps("ticket-name", errors.name)} autoComplete="name" maxLength={120} value={draft.name} onChange={set("name")} />
      </FormField>
      <FormField id="ticket-phone" label={b("Phone number")} error={errors.phone && b(errors.phone)}>
        <input {...fieldProps("ticket-phone", errors.phone)} type="tel" inputMode="tel" autoComplete="tel" maxLength={20} value={draft.phone} onChange={set("phone")} />
      </FormField>
      <FormField id="ticket-email" label={b("Email (optional)")} error={errors.email && b(errors.email)}>
        <input {...fieldProps("ticket-email", errors.email)} type="email" autoComplete="email" maxLength={160} value={draft.email} onChange={set("email")} />
      </FormField>
      {(withOrder || draft.audience === "PHARMACY") && (
        <FormField id="ticket-pharmacy" label={b("Pharmacy name (optional)")}>
          <input {...fieldProps("ticket-pharmacy")} maxLength={160} value={draft.pharmacyName} onChange={set("pharmacyName")} />
        </FormField>
      )}
      {withOrder && (
        <FormField id="ticket-order" label={b("Order number (optional)")}>
          <input {...fieldProps("ticket-order")} inputMode="numeric" maxLength={20} value={draft.orderNumber} onChange={set("orderNumber")} />
        </FormField>
      )}
      <FormField id="ticket-message" label={b("What happened?")} error={errors.message && b(errors.message)}>
        <textarea {...fieldProps("ticket-message", errors.message)} rows={5} maxLength={4000} value={draft.message} onChange={set("message")} />
      </FormField>
      <p className="text-sm text-muted-foreground">
        {b("Do not write passwords or card numbers. Tell us about an illness or a medicine only if we need it to help you.")}
      </p>
      <HiddenField value={draft.website} onChange={(website) => change("website", website)} />
      {problem && <p role="alert" className="text-sm font-medium text-destructive">{b(problem)}</p>}
      <Button type="submit" disabled={sending} className="h-12 w-full rounded-full text-base">{b(sending ? "Sending…" : "Send")}</Button>
    </form>
  );
}
