import Link from "next/link";
import { HelpSearch } from "@/modules/brand/components/HelpSearch";
import { HELP_TOPICS, type HelpTopic } from "@/modules/brand/content/help/articles";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { helpHref } from "@/modules/brand/lib/helpPaths";
import { popularHelp } from "@/modules/brand/lib/helpSearch";

export const generateMetadata = () =>
  brandMetadata({
    title: "Help centre",
    description: "Short answers about ordering, delivery, payment, returns and your account, and for pharmacies on Lylac-One.",
    path: BRAND_PAGES.help.path,
  });

function Topics({ heading, audience }: { heading: string; audience: HelpTopic["audience"] }) {
  return (
    <section className="mt-12">
      <h2 className="text-2xl font-bold">{heading}</h2>
      <ul className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {HELP_TOPICS.filter((topic) => topic.audience === audience).map((topic) => (
          <li key={topic.slug}>
            <Link href={helpHref(topic.slug)} className="block h-full rounded-2xl border bg-card p-5 hover:bg-accent">
              <h3 className="text-lg font-semibold">{topic.name}</h3>
              <p className="mt-1 text-muted-foreground">{topic.summary}</p>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

export default function HelpPage() {
  return (
    <div className="container py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">How can we help?</h1>
      <div className="mt-6"><HelpSearch /></div>
      <section className="mt-12">
        <h2 className="text-2xl font-bold">Popular questions</h2>
        <ul className="mt-4 grid gap-x-8 sm:grid-cols-2">
          {popularHelp().map(({ topic, article }) => (
            <li key={article.slug}>
              <Link href={helpHref(topic.slug, article.slug)} className="block py-2 underline underline-offset-4">{article.title}</Link>
            </li>
          ))}
        </ul>
      </section>
      <Topics heading="For customers" audience="customer" />
      <Topics heading="For pharmacies" audience="pharmacy" />
      <p className="mt-12">
        Nothing here for you? <Link href={BRAND_PAGES.contact.path} className="font-semibold underline">Contact us</Link>.
      </p>
    </div>
  );
}
