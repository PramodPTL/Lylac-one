import type { ReactNode } from "react";
import { Label } from "@/components/ui/label";

export const FIELD_CLASS =
  "mt-1.5 flex w-full rounded-md border border-input bg-background px-3 py-2.5 text-base shadow-xs focus-visible:outline-hidden focus-visible:ring-1 focus-visible:ring-ring aria-invalid:border-destructive";

/** What the control needs to be tied to its label and its message. */
export const fieldProps = (id: string, error?: string) => ({
  id,
  "aria-invalid": Boolean(error),
  "aria-describedby": error ? `${id}-error` : undefined,
  className: FIELD_CLASS,
});

/** A label, the control and what is wrong with it. */
export function FormField({ id, label, error, children }: { id: string; label: string; error?: string; children: ReactNode }) {
  return (
    <div>
      <Label htmlFor={id}>{label}</Label>
      {children}
      {error && <p id={`${id}-error`} className="mt-1 text-sm text-destructive">{error}</p>}
    </div>
  );
}
