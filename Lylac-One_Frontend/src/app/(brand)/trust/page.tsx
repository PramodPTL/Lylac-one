import Link from "next/link";
import { TRUST_POINTS } from "@/modules/brand/content/about";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";

export const generateMetadata = () =>
  brandMetadata({
    title: "Trust and safety",
    description: "Who sells the medicine, who sees your data, how you pay and how to report a problem on Lylac-One.",
    path: BRAND_PAGES.trust.path,
  });

export default function TrustPage() {
  return (
    <div className="container py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">Trust and safety</h1>
      <p className="mt-3 max-w-2xl text-lg text-muted-foreground">What Lylac-One does, what the pharmacy does, and what we do not do.</p>
      <div className="mt-10 grid gap-x-12 gap-y-10 md:grid-cols-2">
        {TRUST_POINTS.map((point) => (
          <section key={point.heading}>
            <h2 className="text-xl font-bold">{point.heading}</h2>
            <ul className="mt-3 list-disc space-y-1.5 pl-5 leading-relaxed">
              {point.points.map((text) => <li key={text}>{text}</li>)}
            </ul>
          </section>
        ))}
      </div>
      <section className="mt-12 rounded-2xl bg-accent p-6 md:p-8">
        <h2 className="text-xl font-bold">Report a problem</h2>
        <p className="mt-2 max-w-2xl">
          Tell the pharmacy first when it is about an order. If that does not solve it,{" "}
          <Link href={BRAND_PAGES.contact.path} className="font-semibold underline">contact Lylac-One</Link> or write to our{" "}
          <Link href={BRAND_PAGES.grievance.path} className="font-semibold underline">grievance officer</Link>.
        </p>
      </section>
    </div>
  );
}
