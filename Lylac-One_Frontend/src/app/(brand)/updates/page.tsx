import { UPDATES } from "@/modules/brand/content/updates";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";

export async function generateMetadata() {
  const b = await getBrandT();
  return brandMetadata({ title: b("What's new"), description: b("What is new in Lylac-One for pharmacies."), path: BRAND_PAGES.updates.path });
}

export default async function UpdatesPage() {
  const b = await getBrandT();
  const day = new Intl.DateTimeFormat(b.locale, { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" });
  return (
    <div className="container max-w-3xl py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">{b("What's new")}</h1>
      <p className="mt-3 text-lg text-muted-foreground">{b("What is new in Lylac-One for pharmacies.")}</p>
      <ol className="mt-8 divide-y border-y">
        {UPDATES.map((update) => (
          <li key={update.title} className="py-6">
            <time dateTime={update.date} className="text-sm text-muted-foreground">{day.format(new Date(`${update.date}T00:00:00Z`))}</time>
            <h2 className="mt-1 text-xl font-bold">{b(update.title)}</h2>
            <p className="mt-1 leading-relaxed">{b(update.text)}</p>
          </li>
        ))}
      </ol>
    </div>
  );
}
