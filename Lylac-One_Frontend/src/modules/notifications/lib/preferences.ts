import type { PersistableCommunicationPreferences, ReadableCommunicationPreferences } from "@/types/api";

/** A choice's key: the sender (store code, or "" for Lylac-One), channel and category. */
export const choiceKey = (choice: { store: { code?: string | null } | string | null; channel: string; category: string }) =>
  `${(typeof choice.store === "string" ? choice.store : choice.store?.code) || ""}|${choice.channel}|${choice.category}`;

/** The body to save: every choice shown, with the switches as set, and the consent version shown. */
export function preferencesBody(
  shown: ReadableCommunicationPreferences,
  switches: Record<string, boolean>,
): PersistableCommunicationPreferences {
  return {
    consentTextVersion: shown.consentTextVersion,
    preferences: shown.preferences.map((choice) => ({
      store: choice.store?.code ?? null,
      channel: choice.channel,
      category: choice.category,
      optedIn: switches[choiceKey(choice)] ?? choice.optedIn,
    })),
  };
}
