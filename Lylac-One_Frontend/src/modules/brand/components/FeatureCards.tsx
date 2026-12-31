import Link from "next/link";
import { ArrowRight } from "lucide-react";
import { featureHref, liveFeatureGroups } from "../content/features";
import { getBrandT } from "../i18n/server";

/** The feature groups as links to their pages; `except` leaves out the page the visitor is on. */
export async function FeatureCards({ except }: { except?: string }) {
  const b = await getBrandT();
  return (
    <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
      {liveFeatureGroups().filter((group) => group.id !== except).map((group) => (
        <li key={group.id}>
          <Link href={featureHref(group.id)} className="group flex h-full flex-col rounded-2xl border bg-card p-6 hover:border-primary focus-visible:border-primary">
            <span className="flex items-center justify-between gap-3 text-lg font-bold">
              {b(group.name)}
              <ArrowRight aria-hidden className="h-5 w-5 shrink-0 text-primary transition-transform group-hover:translate-x-1 motion-reduce:transition-none" />
            </span>
            <span className="mt-1 text-muted-foreground">{b(group.summary)}</span>
          </Link>
        </li>
      ))}
    </ul>
  );
}
