// Screens that still show invented data (plan module 7.1, audit P2-1). They stay hidden until
// their backend exists. NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true shows them again, for design work
// only; never set it for a public deployment.
export const PREVIEW_SCREENS: ReadonlySet<string> = new Set([
  "edit-profile",
  "addresses",
  "prescription-history",
  "uploaded-prescriptions",
  "saved-pharmacies",
  "notifications",
  "payment-methods",
  "wallet",
  "loyalty",
  "family",
  "health-records",
  "reminders",
  "coupons",
  "referral",
  "help",
  "contact",
  "privacy-policy",
  "terms",
  "about",
  "upload",
]);

export function previewScreensOn(): boolean {
  return process.env.NEXT_PUBLIC_SHOW_PREVIEW_SCREENS === "true";
}

/** Whether a screen may be shown: real screens always, preview screens only with the flag. */
export function isScreenAvailable(
  name: string | null | undefined,
  showPreview = previewScreensOn(),
): boolean {
  if (!name) return false;
  return showPreview || !PREVIEW_SCREENS.has(name);
}
