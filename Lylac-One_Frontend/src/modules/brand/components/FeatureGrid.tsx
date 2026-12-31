import Link from "next/link";
import { Check } from "lucide-react";
import { getBrandT } from "../i18n/server";
import { featureHref, liveFeatureGroups } from "../content/features";

/** What a pharmacy can do today, by job. Planned features never show (content/features.ts). */
export async function FeatureGrid() {
  const b = await getBrandT();
  return (
    <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
      {liveFeatureGroups().map((group) => (
        <li key={group.id} className="flex flex-col rounded-2xl border bg-card p-6">
          <h3 className="text-lg font-bold">{b(group.name)}</h3>
          <p className="mt-1 text-muted-foreground">{b(group.summary)}</p>
          <ul className="mb-4 mt-4 space-y-2 text-sm">
            {group.features.map((feature) => (
              <li key={feature.name} className="flex gap-2">
                <Check aria-hidden className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
                {b(feature.name)}
              </li>
            ))}
          </ul>
          <Link href={featureHref(group.id)} className="mt-auto py-1 text-sm font-semibold text-primary underline underline-offset-4">
            {b("More about: {topic}", { topic: b(group.name) })}
          </Link>
        </li>
      ))}
    </ul>
  );
}
