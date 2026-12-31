"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { isApiError } from "@/lib/api";
import { isPhone, sendProblem } from "../lib/publicForm";
import { useBrandT } from "@/modules/brand/i18n/BrandTextsProvider";
import { brandMsg } from "@/modules/brand/i18n/brandTexts";
import { findTicket, type PublicTicket, type TicketStatus as Status } from "../services/support.service";
import { FormField, fieldProps } from "./FormField";

const STATUS: Record<Status, { label: string; text: string }> = {
  NEW: { label: brandMsg("New"), text: brandMsg("We have your question and have not answered it yet.") },
  IN_PROGRESS: { label: brandMsg("In progress"), text: brandMsg("We are working on it.") },
  WAITING: { label: brandMsg("Waiting for you"), text: brandMsg("We need something from you. Read our answer below.") },
  RESOLVED: { label: brandMsg("Resolved"), text: brandMsg("We think this is solved. If it is not, send us a new question with this ticket number.") },
};

const day = (iso: string, locale: string) =>
  new Date(iso).toLocaleString(locale, { day: "numeric", month: "long", year: "numeric", hour: "numeric", minute: "2-digit", timeZone: "Asia/Kolkata" });

/** Follow a ticket with its number and the phone it was sent with (module 4.4). */
export function TicketStatus() {
  const b = useBrandT();
  const [number, setNumber] = useState("");
  const [phone, setPhone] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [ticket, setTicket] = useState<PublicTicket | null>(null);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    setTicket(null);
    if (!number.trim() || !isPhone(phone)) {
      setError(brandMsg("Enter the ticket number and the 10-digit phone number you sent it with."));
      return;
    }
    setError("");
    setBusy(true);
    try {
      const found = await findTicket(number, phone);
      setTicket(found);
      if (!found) setError(brandMsg("No ticket has this number and phone number. Check both and try again."));
    } catch (caught) {
      setError(sendProblem(isApiError(caught) ? caught : null));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="rounded-2xl border bg-card p-6">
      <form noValidate onSubmit={submit} aria-label={b("Check a ticket")} className="space-y-5">
        <FormField id="status-number" label={b("Ticket number")}>
          <input {...fieldProps("status-number")} autoComplete="off" autoCapitalize="characters" placeholder="LY-" maxLength={20} value={number} onChange={(event) => setNumber(event.target.value)} />
        </FormField>
        <FormField id="status-phone" label={b("Your phone number")}>
          <input {...fieldProps("status-phone")} type="tel" inputMode="tel" autoComplete="tel" maxLength={20} value={phone} onChange={(event) => setPhone(event.target.value)} />
        </FormField>
        {error && <p role="alert" className="text-sm font-medium text-destructive">{b(error)}</p>}
        <Button type="submit" variant="outline" disabled={busy} className="h-12 w-full rounded-full text-base">{b(busy ? "Looking…" : "Check")}</Button>
      </form>
      {ticket && (
        <section role="status" className="mt-6 border-t pt-5">
          <h3 className="text-lg font-bold">{ticket.number}: {b(STATUS[ticket.status].label)}</h3>
          <p className="mt-1">{b(STATUS[ticket.status].text)}</p>
          <p className="mt-1 text-sm text-muted-foreground">{b("Sent on {date}", { date: day(ticket.createdAt, b.locale) })}</p>
          {ticket.replies.length > 0 && (
            <ol className="mt-4 space-y-3">
              {ticket.replies.map((reply) => (
                <li key={reply.createdAt} className="rounded-xl bg-accent p-4">
                  <p className="text-sm font-semibold">Lylac-One, {day(reply.createdAt, b.locale)}</p>
                  <p className="mt-1 whitespace-pre-line">{reply.message}</p>
                </li>
              ))}
            </ol>
          )}
        </section>
      )}
    </div>
  );
}
