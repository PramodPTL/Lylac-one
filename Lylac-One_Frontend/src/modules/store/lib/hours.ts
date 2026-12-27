import { type Translate, english, msg } from "@/i18n/translate";

// A pharmacy's weekly hours and whether it is open now (customer frontend 6.7), always in the
// pharmacy's own time zone, never the browser's. Stores carry no time-zone field yet; they are all
// in India, so Asia/Kolkata is used. Days are 1 = Monday to 7 = Sunday. Hours saved without days
// count for every day. A day with no entry says nothing: no hours are guessed.

export interface HoursEntry {
  dayOfWeek?: number | null;
  /** "HH:mm" (24-hour), or null. */
  openingTime?: string | null;
  closingTime?: string | null;
  closed?: boolean;
  twentyFourHours?: boolean;
}

export const STORE_TIME_ZONE = "Asia/Kolkata";
const DAY_NAMES = [
  msg("Monday"), msg("Tuesday"), msg("Wednesday"), msg("Thursday"), msg("Friday"), msg("Saturday"), msg("Sunday"),
];

const minutes = (value: string | null | undefined): number | null => {
  const match = value?.match(/^(\d{1,2}):(\d{2})/);
  if (!match) return null;
  const total = Number(match[1]) * 60 + Number(match[2]);
  return total >= 0 && total <= 24 * 60 ? total : null;
};

/** 12-hour time with AM/PM, as people in India write it: "9 AM", "9:30 PM", "12 midnight". */
export function clockText(total: number, t: Translate = english): string {
  const day = ((total % 1440) + 1440) % 1440;
  if (day === 0) return t("12 midnight");
  if (day === 720) return t("12 noon");
  const hour = Math.floor(day / 60);
  const minute = day % 60;
  return `${hour % 12 || 12}${minute ? `:${String(minute).padStart(2, "0")}` : ""} ${hour >= 12 ? "PM" : "AM"}`;
}

/** The entry for a day (1 to 7), or undefined when the store set none. */
function entryFor(hours: HoursEntry[], day: number): HoursEntry | undefined {
  const dated = hours.some((entry) => entry.dayOfWeek != null);
  return dated ? hours.find((entry) => entry.dayOfWeek === day) : hours[0];
}

interface Span {
  open: number;
  close: number; // may be above 1440 when the pharmacy closes after midnight
  allDay: boolean;
}

function spanOf(entry: HoursEntry | undefined): Span | null {
  if (!entry || entry.closed) return null;
  if (entry.twentyFourHours) return { open: 0, close: 1440, allDay: true };
  const open = minutes(entry.openingTime);
  const close = minutes(entry.closingTime);
  if (open === null || close === null || open === close) return null;
  return { open, close: close > open ? close : close + 1440, allDay: false };
}

export interface DayHours {
  day: number;
  name: string;
  text: string;
}

/** The seven days, Monday first, as text; empty when the store set no hours. */
export function weeklyHours(hours: HoursEntry[] | null | undefined, t: Translate = english): DayHours[] {
  const entries = Array.isArray(hours) ? hours : [];
  if (!entries.length) return [];
  return DAY_NAMES.map((name, index) => {
    const entry = entryFor(entries, index + 1);
    let text = t("Not given");
    if (entry?.closed) text = t("Closed");
    else if (entry?.twentyFourHours) text = t("Open 24 hours");
    else {
      const span = spanOf(entry);
      if (span) text = t("{from} to {until}", { from: clockText(span.open, t), until: clockText(span.close, t) });
    }
    return { day: index + 1, name: t(name), text };
  });
}

/** The weekday (1 = Monday) and minutes after midnight of a moment in a time zone. */
export function localTime(now: Date, zone = STORE_TIME_ZONE): { day: number; minute: number } {
  const parts = new Intl.DateTimeFormat("en-US", {
    timeZone: zone,
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(now);
  const part = (type: string) => parts.find((p) => p.type === type)?.value ?? "";
  return {
    day: ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].indexOf(part("weekday")) + 1,
    minute: Number(part("hour")) * 60 + Number(part("minute")),
  };
}

export interface OpenState {
  open: boolean;
  text: string;
}

/**
 * Whether the pharmacy is open at this moment in its time zone, with when it closes or opens next.
 * Null when the store set no hours, or when the days around now have none to go by.
 */
export function openNow(
  hours: HoursEntry[] | null | undefined,
  now: Date = new Date(),
  zone = STORE_TIME_ZONE,
  t: Translate = english,
): OpenState | null {
  const entries = Array.isArray(hours) ? hours : [];
  if (!entries.length) return null;
  const { day, minute } = localTime(now, zone);
  const dayAt = (offset: number) => ((day - 1 + offset + 7 * 2) % 7) + 1;

  const today = spanOf(entryFor(entries, day));
  if (today?.allDay) return { open: true, text: t("Open 24 hours today") };
  if (today && minute >= today.open && minute < today.close) {
    return { open: true, text: t("Open now, closes {time}", { time: clockText(today.close, t) }) };
  }
  // Last night's hours that run past midnight.
  const yesterday = spanOf(entryFor(entries, dayAt(-1)));
  if (yesterday && !yesterday.allDay && yesterday.close > 1440 && minute < yesterday.close - 1440) {
    return { open: true, text: t("Open now, closes {time}", { time: clockText(yesterday.close, t) }) };
  }
  if (today && minute < today.open) return { open: false, text: t("Closed, opens {time}", { time: clockText(today.open, t) }) };
  for (let offset = 1; offset <= 7; offset++) {
    const next = spanOf(entryFor(entries, dayAt(offset)));
    if (!next) continue;
    const day = t(offset === 1 ? "tomorrow" : DAY_NAMES[dayAt(offset) - 1]);
    return {
      open: false,
      text: next.allDay
        ? t("Closed, open 24 hours {day}", { day })
        : t("Closed, opens {time} {day}", { time: clockText(next.open, t), day }),
    };
  }
  return { open: false, text: t("Closed") };
}
