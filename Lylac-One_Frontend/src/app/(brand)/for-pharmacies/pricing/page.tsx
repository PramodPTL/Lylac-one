import type { Metadata } from "next";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { CtaBand } from "@/modules/brand/components/CtaBand";
import { SampleLabel } from "@/modules/brand/components/SampleLabel";
import { PLANS, PLANS_ARE_EXAMPLES, planRows } from "@/modules/brand/content/pricing";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { requirePublished } from "@/modules/brand/lib/unpublished";

export async function generateMetadata(): Promise<Metadata> {
  requirePublished("pricing");
  const b = await getBrandT();
  const metadata = await brandMetadata({
    title: b("Pricing"),
    description: b("The Lylac-One plans for a pharmacy, and what each one holds."),
    path: BRAND_PAGES.pricing.path,
  });
  return BRAND_PAGES.pricing.ready ? metadata : { ...metadata, robots: { index: false } };
}

export default async function PricingPage() {
  requirePublished("pricing");
  const b = await getBrandT();
  const rupees = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 0 });
  return (
    <>
      <div className="container py-10 md:py-16">
        <h1 className="text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{b("Plans for your pharmacy")}</h1>
        {PLANS_ARE_EXAMPLES && (
          <p role="note" className="mt-4 flex max-w-2xl flex-wrap items-center gap-2 rounded-xl border bg-muted p-4">
            <SampleLabel /> {b("These plans are examples. No price has been set.")}
          </p>
        )}
        <ul className="mt-8 grid gap-5 md:grid-cols-3">
          {PLANS.map((plan) => (
            <li key={plan.id} className="flex flex-col rounded-2xl border bg-card p-6">
              <h2 className="text-xl font-bold">{b(plan.name)}</h2>
              <p className="mt-1 text-muted-foreground">{b(plan.summary)}</p>
              <p className="my-6 text-2xl font-extrabold">
                {plan.monthlyPrice === null ? b("Price not set") : b("{price} a month", { price: rupees.format(plan.monthlyPrice) })}
              </p>
              <Button asChild variant="outline" className="mt-auto h-11 rounded-full">
                <Link href={BRAND_PAGES.demo.path}>{b("Request a demo")}</Link>
              </Button>
            </li>
          ))}
        </ul>

        <h2 className="mt-14 text-2xl font-bold">{b("Compare the plans")}</h2>
        <div className="mt-6 overflow-x-auto" role="region" aria-label={b("Compare the plans")} tabIndex={0}>
          <table className="w-full min-w-[36rem] border-collapse text-left">
            <thead>
              <tr className="border-b">
                <th scope="col" className="py-3 pr-4 font-semibold">{b("What it holds")}</th>
                {PLANS.map((plan) => <th key={plan.id} scope="col" className="px-4 py-3 font-semibold">{b(plan.name)}</th>)}
              </tr>
            </thead>
            <tbody>
              {planRows().map(({ group, included }) => (
                <tr key={group.id} className="border-b">
                  <th scope="row" className="py-3 pr-4 font-normal">{b(group.name)}</th>
                  {included.map((yes, index) => <td key={PLANS[index].id} className="px-4 py-3">{yes ? b("Yes") : b("No")}</td>)}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
      <CtaBand title={b("Not sure which one fits?")} text={b("Tell us how your pharmacy works, and we help you choose.")} />
    </>
  );
}
