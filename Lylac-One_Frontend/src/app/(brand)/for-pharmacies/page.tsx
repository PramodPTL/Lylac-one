import Link from "next/link";
import { Button } from "@/components/ui/button";
import { CtaBand } from "@/modules/brand/components/CtaBand";
import { FaqList } from "@/modules/brand/components/FaqList";
import { FeatureGrid } from "@/modules/brand/components/FeatureGrid";
import { ProductTour } from "@/modules/brand/components/ProductTour";
import { StepList } from "@/modules/brand/components/StepList";
import { CONTROL, OWNER_FAQS, PROBLEMS } from "@/modules/brand/content/forPharmacies";
import { PHARMACY_STEPS } from "@/modules/brand/content/howItWorks";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { DemoRequestForm } from "@/modules/support/components/DemoRequestForm";

export async function generateMetadata() {
  const b = await getBrandT();
  return brandMetadata({
    title: b("For pharmacies"),
    description: b("Your pharmacy's own online store, under your own name, with counter billing, stock and GST reports in one place."),
    path: BRAND_PAGES.forPharmacies.path,
  });
}

/** A store visitors may open to see how one looks. Without it, the button goes to the pictures below. */
const sampleStore = process.env.NEXT_PUBLIC_SAMPLE_STORE;

const heading = "text-2xl font-bold text-balance md:text-3xl";

export default async function ForPharmaciesPage() {
  const b = await getBrandT();
  return (
    <>
      <section className="bg-accent">
        <div className="container py-14 md:py-24">
          <h1 className="max-w-3xl text-4xl font-extrabold tracking-tight text-balance md:text-5xl">
            {b("Your pharmacy's own online store, under your own name")}
          </h1>
          <p className="mt-5 max-w-2xl text-lg">
            {b("Customers order from you on their phone. You bill, manage stock and see your GST figures in the same place.")}
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <Button asChild className="h-12 rounded-full px-7 text-base">
              <Link href={BRAND_PAGES.demo.path}>{b("Request a demo")}</Link>
            </Button>
            <Button asChild variant="outline" className="h-12 rounded-full px-7 text-base">
              {sampleStore ? <Link href={`/${sampleStore}`}>{b("See a sample store")}</Link> : <a href="#tour">{b("See how it looks")}</a>}
            </Button>
          </div>
        </div>
      </section>

      <section className="container py-14">
        <h2 className={heading}>{b("What makes it hard today")}</h2>
        <ul className="mt-6 grid gap-6 md:grid-cols-3">
          {PROBLEMS.map((problem) => (
            <li key={problem.title}>
              <h3 className="text-lg font-semibold">{b(problem.title)}</h3>
              <p className="mt-1 text-muted-foreground">{b(problem.text)}</p>
            </li>
          ))}
        </ul>
      </section>

      <section id="tour" className="scroll-mt-20 bg-secondary text-secondary-foreground">
        <div className="container py-14">
          <h2 className={heading}>{b("See how it works")}</h2>
          <div className="mt-8"><ProductTour /></div>
        </div>
      </section>

      <section className="container py-14">
        <h2 className={heading}>{b("What you can do today")}</h2>
        <div className="mt-6"><FeatureGrid /></div>
      </section>

      <CtaBand title={b("See it with your own questions")} text={b("We show you the store, the order screen and the billing counter.")} />

      <section className="container py-14">
        <h2 className={heading}>{b("You stay in control")}</h2>
        <ul className="mt-6 grid gap-6 sm:grid-cols-2 lg:grid-cols-4">
          {CONTROL.map((point) => (
            <li key={point.title}>
              <h3 className="text-lg font-semibold">{b(point.title)}</h3>
              <p className="mt-1 text-muted-foreground">{b(point.text)}</p>
            </li>
          ))}
        </ul>
      </section>

      <section className="border-t">
        <div className="container py-14">
          <h2 className={`${heading} mb-6`}>{b("How joining works")}</h2>
          <StepList steps={PHARMACY_STEPS.map((step) => ({ title: b(step.title), text: b(step.text) }))} />
        </div>
      </section>

      <section className="border-t">
        <div className="container py-14">
          <h2 className={`${heading} mb-6`}>{b("Questions owners ask")}</h2>
          <FaqList faqs={OWNER_FAQS.map((faq) => ({ question: b(faq.question), answer: b(faq.answer) }))} />
        </div>
      </section>

      <section className="bg-accent">
        <div className="container grid gap-8 py-14 md:grid-cols-2">
          <div>
            <h2 className={heading}>{b("Request a demo")}</h2>
            <p className="mt-3 max-w-md text-lg">{b("Leave your number. We call you to fix a time, and answer your questions.")}</p>
          </div>
          <DemoRequestForm />
        </div>
      </section>
    </>
  );
}
