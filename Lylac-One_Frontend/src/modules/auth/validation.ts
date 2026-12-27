import { msg } from "@/i18n/translate";

// Field checks shared by sign-up and the account screens (plan modules 2.2 and 2.3).
// The password rule mirrors the backend policy: 6 to 12 characters with a digit,
// a lowercase and an uppercase letter.

export const PASSWORD_RULE = msg('6 to 12 characters, with an uppercase letter, a lowercase letter and a number.');
const WRONG_PASSWORD_FORM = msg('Password must be 6 to 12 characters, with an uppercase letter, a lowercase letter and a number.');

export function passwordProblem(password: string): string | null {
  if (!password) return msg('Enter a password.');
  if (password.length < 6 || password.length > 12) return WRONG_PASSWORD_FORM;
  if (!/\d/.test(password) || !/[a-z]/.test(password) || !/[A-Z]/.test(password)) {
    return WRONG_PASSWORD_FORM;
  }
  return null;
}

export function emailProblem(email: string): string | null {
  if (!email) return msg('Enter your email address.');
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim()) ? null : msg('Enter a valid email address.');
}

/** Accepts 10 to 15 digits, with optional +, spaces and dashes. Empty is allowed unless required. */
export function phoneProblem(phone: string, required = false): string | null {
  const digits = (phone || '').replace(/[\s-]/g, '');
  if (!digits) return required ? msg('Enter your phone number.') : null;
  return /^\+?\d{10,15}$/.test(digits) ? null : msg('Enter a valid phone number.');
}

/** Splits "First Last Name" into first name and the rest. */
export function splitName(full: string): { firstName: string; lastName: string } {
  const parts = (full || '').trim().split(/\s+/).filter(Boolean);
  return { firstName: parts[0] ?? '', lastName: parts.slice(1).join(' ') };
}
