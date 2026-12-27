import { msg } from "@/i18n/translate";

// One wording for every order call's failure (customer frontend Phase 4, 4.7). lib/api.ts
// rejects with an ApiError carrying the status; raw server text and stack traces are never shown.

type MaybeApiError = { status?: number; isNetwork?: boolean; message?: string } | null | undefined;

export function orderErrorMessage(error: unknown, fallback = msg("Something went wrong. Please try again.")): string {
  const e = (error && typeof error === "object" ? error : null) as MaybeApiError;
  if (!e) return fallback;
  if (e.isNetwork) return msg("You seem to be offline. Check your connection and try again.");
  switch (e.status) {
    case 401:
      return msg("Please sign in again to see your orders.");
    case 403:
    case 404:
      return msg("We couldn't find this order.");
    case 409:
      return msg("This order changed in the meantime. Refresh to see where it stands.");
    case 400:
      return msg("That request could not be handled. Please check and try again.");
    default:
      return fallback;
  }
}
