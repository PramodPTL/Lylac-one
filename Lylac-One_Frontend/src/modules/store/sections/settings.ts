// Section settings (storefront plan §7.4). Settings are a JSON object in the section's
// CONFIGURATION. Bad settings never throw: a section that cannot be read is skipped.

export type SectionSettings = Record<string, unknown>;

export type Audience = "ALL" | "GUEST" | "SIGNED_IN";

/** The settings object, or an empty one when the value is missing or not a JSON object. */
export function parseSettings(configuration: unknown): SectionSettings {
  let value: unknown = configuration;
  if (typeof configuration === "string") {
    try {
      value = JSON.parse(configuration);
    } catch {
      return {};
    }
  }
  return value && typeof value === "object" && !Array.isArray(value) ? (value as SectionSettings) : {};
}

/** The settings version: 0 for today's format, 1 once the new editor has saved the section. */
export function settingsVersion(settings: SectionSettings): number {
  return typeof settings.v === "number" && Number.isFinite(settings.v) ? settings.v : 0;
}

const INDIA_OFFSET = "+05:30";
const LOCAL_MINUTE = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/;

/** An India time such as 2027-01-10T00:00 as an instant, or null when it is not one. */
export function indiaTime(value: unknown): Date | null {
  if (typeof value !== "string" || !LOCAL_MINUTE.test(value)) return null;
  const date = new Date(`${value}:00${INDIA_OFFSET}`);
  return Number.isNaN(date.getTime()) ? null : date;
}

/** Whether the section's dates allow it now. The end minute is included. */
export function isLive(settings: SectionSettings, now: Date): boolean {
  const starts = indiaTime(settings.startsAt);
  const ends = indiaTime(settings.endsAt);
  if (starts && now.getTime() < starts.getTime()) return false;
  if (ends && now.getTime() >= ends.getTime() + 60_000) return false;
  return true;
}

/** Whether the section is meant for this shopper. A display choice, never a permission. */
export function audienceAllows(settings: SectionSettings, signedIn: boolean): boolean {
  const audience = settings.audience;
  if (audience === "GUEST") return !signedIn;
  if (audience === "SIGNED_IN") return signedIn;
  return true;
}

export function numberSetting(settings: SectionSettings, key: string, fallback: number, min: number, max: number) {
  const value = settings[key];
  if (typeof value !== "number" || !Number.isFinite(value)) return fallback;
  return Math.min(max, Math.max(min, Math.round(value)));
}

export function stringSetting(settings: SectionSettings, key: string, max = 1000): string | undefined {
  const value = settings[key];
  return typeof value === "string" && value.trim() ? value.trim().slice(0, max) : undefined;
}

export function idList(settings: SectionSettings, key: string, max: number): number[] {
  const value = settings[key];
  if (!Array.isArray(value)) return [];
  return value.filter((id): id is number => typeof id === "number" && Number.isInteger(id) && id > 0).slice(0, max);
}
