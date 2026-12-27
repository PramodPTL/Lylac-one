"use client";

import { useSyncExternalStore } from "react";
import { openNow, weeklyHours, localTime, type HoursEntry } from "../lib/hours";
import { useT } from "@/i18n/LanguageProvider";

const noChange = () => () => {};

/**
 * Whether the pharmacy is open now in its own time zone (customer frontend 6.7). Shown only in the
 * browser, after hydration: the server's clock would give another answer than the visitor's page.
 */
export function useOpenNow(hours: HoursEntry[] | null | undefined) {
  const t = useT();
  const hydrated = useSyncExternalStore(noChange, () => true, () => false);
  return hydrated ? openNow(hours, undefined, undefined, t) : null;
}

export function OpenNowText({ hours, className }: { hours: HoursEntry[] | null | undefined; className?: string }) {
  const state = useOpenNow(hours);
  if (!state) return null;
  return (
    <span className={className}>
      <span
        aria-hidden
        className={`inline-block w-2 h-2 rounded-full mr-1.5 align-middle ${state.open ? "bg-emerald-600" : "bg-muted-foreground"}`}
      />
      {state.text}
    </span>
  );
}

/** The week's hours, Monday first, with today's row marked (in the pharmacy's zone). */
export function WeeklyHoursTable({ hours }: { hours: HoursEntry[] | null | undefined }) {
  const t = useT();
  const hydrated = useSyncExternalStore(noChange, () => true, () => false);
  const days = weeklyHours(hours, t);
  if (!days.length) return null;
  const today = hydrated ? localTime(new Date()).day : null;
  return (
    <table className="w-full text-sm">
      <caption className="sr-only">{t("Opening hours")}</caption>
      <tbody>
        {days.map((day) => (
          <tr key={day.day} className={`border-t ${day.day === today ? "font-semibold" : ""}`} aria-current={day.day === today ? "date" : undefined}>
            <th scope="row" className="py-2 pr-4 text-left font-medium">
              {day.name}
              {day.day === today && <span className="sr-only"> {t("(today)")}</span>}
            </th>
            <td className="py-2">{day.text}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
