/** A page of this site to go back to after signing in, or null for anything else. */
export function safeReturnPath(value: string | null | undefined): string | null {
  // "//host" and "/\host" are read by browsers as another site.
  if (!value || !value.startsWith("/") || /^\/[/\\]/.test(value) || /[\u0000-\u001f]/.test(value)) return null;
  return value;
}
