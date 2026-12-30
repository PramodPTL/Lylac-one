// Shared by Lylac-One's public forms: the demo request and the support ticket.
import { brandMsg } from "@/modules/brand/i18n/brandTexts";
import type { ApiError } from "@/lib/api";

/** An Indian phone number, however it is typed. The same rule as the API's PublicFormText.phone. */
export function isPhone(value: string): boolean {
  const digits = value.replace(/[\s()+.-]/g, "").replace(/^(91|0)(?=\d{10}$)/, "");
  return /^[1-9]\d{9}$/.test(digits);
}

/** What to tell a visitor whose form did not arrive. */
export function sendProblem(error: Pick<ApiError, "status" | "message"> | null): string {
  if (error?.status === 429) return brandMsg("You have sent several forms in a short time. Wait 15 minutes and try again.");
  if (error?.status === 400 && error.message) return error.message;
  return brandMsg("Your form did not reach us. Check your internet connection and try again.");
}
