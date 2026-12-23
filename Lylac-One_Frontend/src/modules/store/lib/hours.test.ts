import { describe, expect, it } from "vitest";
import { clockText, localTime, openNow, weeklyHours, type HoursEntry } from "./hours";

// 2026-12-23 is a Wednesday (day 3). Times are given in UTC; India is UTC+5:30.
const at = (iso: string) => new Date(iso);
const week: HoursEntry[] = [
  { dayOfWeek: 1, openingTime: "09:00", closingTime: "21:00" },
  { dayOfWeek: 2, openingTime: "09:00", closingTime: "21:00" },
  { dayOfWeek: 3, openingTime: "09:00", closingTime: "21:30" },
  { dayOfWeek: 4, openingTime: "09:00", closingTime: "21:00" },
  { dayOfWeek: 5, openingTime: "18:00", closingTime: "02:00" },
  { dayOfWeek: 6, twentyFourHours: true },
  { dayOfWeek: 7, closed: true },
];

describe("weeklyHours", () => {
  it("lists every day, Monday first, and says nothing invented", () => {
    const days = weeklyHours(week);
    expect(days.map((d) => d.text)).toEqual([
      "9 AM to 9 PM",
      "9 AM to 9 PM",
      "9 AM to 9:30 PM",
      "9 AM to 9 PM",
      "6 PM to 2 AM",
      "Open 24 hours",
      "Closed",
    ]);
    expect(weeklyHours([{ dayOfWeek: 1, openingTime: "10:00", closingTime: "20:00" }])[1].text).toBe("Not given");
    expect(weeklyHours([])).toEqual([]);
    expect(weeklyHours([{ openingTime: "08:00", closingTime: "20:00" }]).every((d) => d.text === "8 AM to 8 PM")).toBe(true);
  });
});

describe("openNow", () => {
  it("uses the pharmacy's zone, not the browser's", () => {
    // 15:00 UTC on Wednesday is 8:30 PM in India: open until 9:30 PM.
    expect(localTime(at("2026-12-23T15:00:00Z"))).toEqual({ day: 3, minute: 20 * 60 + 30 });
    expect(openNow(week, at("2026-12-23T15:00:00Z"))).toEqual({ open: true, text: "Open now, closes 9:30 PM" });
  });

  it("says when it opens, today or on a later day", () => {
    // 02:00 UTC Wednesday = 7:30 AM India.
    expect(openNow(week, at("2026-12-23T02:00:00Z"))).toEqual({ open: false, text: "Closed, opens 9 AM" });
    // 17:00 UTC Wednesday = 10:30 PM India: opens tomorrow (Thursday).
    expect(openNow(week, at("2026-12-23T17:00:00Z"))).toEqual({ open: false, text: "Closed, opens 9 AM tomorrow" });
    // Sunday 12:00 India (06:30 UTC) is closed; Monday opens 9 AM.
    expect(openNow(week, at("2026-12-27T06:30:00Z"))).toEqual({ open: false, text: "Closed, opens 9 AM tomorrow" });
  });

  it("handles hours past midnight and 24-hour days", () => {
    // Friday 11 PM India (17:30 UTC): open until 2 AM.
    expect(openNow(week, at("2026-12-25T17:30:00Z"))).toEqual({ open: true, text: "Open now, closes 2 AM" });
    // Saturday 1 AM India is inside Friday's hours, and Saturday is 24 hours anyway.
    expect(openNow(week, at("2026-12-25T19:30:00Z"))?.open).toBe(true);
    expect(openNow(week, at("2026-12-26T06:30:00Z"))).toEqual({ open: true, text: "Open 24 hours today" });
    // A store open 18:00 to 02:00 every day: 1 AM is open, 3 AM is closed until 6 PM.
    const nightly: HoursEntry[] = [{ openingTime: "18:00", closingTime: "02:00" }];
    expect(openNow(nightly, at("2026-12-23T19:30:00Z"))).toEqual({ open: true, text: "Open now, closes 2 AM" });
    expect(openNow(nightly, at("2026-12-23T21:30:00Z"))).toEqual({ open: false, text: "Closed, opens 6 PM" });
  });

  it("gives no state without hours, and 'Closed' when no day opens", () => {
    expect(openNow([], at("2026-12-23T10:00:00Z"))).toBeNull();
    expect(openNow([{ dayOfWeek: 1, closed: true }], at("2026-12-23T10:00:00Z"))).toEqual({ open: false, text: "Closed" });
  });

  it("writes times as people in India do", () => {
    expect(clockText(0)).toBe("12 midnight");
    expect(clockText(720)).toBe("12 noon");
    expect(clockText(1440 + 120)).toBe("2 AM");
    expect(clockText(13 * 60 + 5)).toBe("1:05 PM");
  });
});
