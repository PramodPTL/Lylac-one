import type { LucideIcon } from "lucide-react";
import { NAMED_ICONS } from "@/lib/icons";

/** The icon a data record names, such as a category's, or the fallback (plan module 7.5). */
export function NamedIcon({ name, fallback: Fallback, className }: { name: unknown; fallback: LucideIcon; className?: string }) {
  const Icon = typeof name === "string" && Object.prototype.hasOwnProperty.call(NAMED_ICONS, name) ? NAMED_ICONS[name] : null;
  return Icon ? <Icon className={className} /> : <Fallback className={className} />;
}
