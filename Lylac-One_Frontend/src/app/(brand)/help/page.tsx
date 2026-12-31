import Link from "next/link";
import { HelpSearch } from "@/modules/brand/components/HelpSearch";
import { HELP_TOPICS, type HelpTopic } from "@/modules/brand/content/help/articles";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { helpHref } from "@/modules/brand/lib/helpPaths";
import { popularHelp } from "@/modules/brand/lib/helpSearch";

export async function generateMetadata() {
  const b = await getBrandT();
  return brandMetadata({
    title: b("Help centre"),
    description: b("Short answers about ordering, delivery, payment, returns and your account, and for pharmacies on Lylac-One."),
    path: BRAND_PAGES.help.path,
  });
}

async function Topics({ heading, audience }: { heading: string; audience: HelpTopic["audience"] }) {
  const b = await getBrandT();
  return (
    <section className="mt-12">
      <h2 className="text-2xl font-bold">{heading}</h2>
      <ul className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {HELP_TOPICS.filter((topic) => topic.audience === audience).map((topic) => (
          <li key={topic.slug}>
            <Link href={helpHref(topic.slug)} className="block h-full rounded-2xl border bg-card p-5 hover:bg-accent">
              <h3 className="text-lg font-semibold">{b(topic.name)}</h3>
              <p className="mt-1 text-muted-foreground">{b(topic.summary)}</p>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

export default async function HelpPage() {
  const b = await getBrandT();
  return (
    <div className="container py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">{b("How can we help?")}</h1>
      <div className="mt-6"><HelpSearch /></div>
      <section className="mt-12">
        <h2 className="text-2xl font-bold">{b("Popular questions")}</h2>
        <ul className="mt-4 grid gap-x-8 sm:grid-cols-2">
          {popularHelp().map(({ topic, article }) => (
            <li key={article.slug}>
              <Link href={helpHref(topic.slug, article.slug)} className="block py-2 underline underline-offset-4">{b(article.title)}</Link>
            </li>
          ))}
        </ul>
      </section>
      <Topics heading={b("For customers")} audience="customer" />
      <Topics heading={b("For pharmacies")} audience="pharmacy" />
      <p className="mt-12">
        {b("Nothing here for you?")} <Link href={BRAND_PAGES.contact.path} className="font-semibold underline">{b("Contact us")}</Link>
      </p>
    </div>
  );
}
