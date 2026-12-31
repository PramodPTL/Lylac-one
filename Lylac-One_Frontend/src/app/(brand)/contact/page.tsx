import Link from "next/link";
import { FactList } from "@/modules/brand/components/PolicyDocument";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";

export const generateMetadata = () =>
  brandMetadata({
    title: "Contact",
    description: "How to reach your pharmacy about an order, and how to reach Lylac-One about your account or the website.",
    path: BRAND_PAGES.contact.path,
  });

export default function ContactPage() {
  return (
    <div className="container py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">Contact</h1>
      <div className="mt-8 grid gap-10 md:grid-cols-2">
        <section>
          <h2 className="text-xl font-bold">I am a customer</h2>
          <p className="mt-2 leading-relaxed">
            For a medicine, a delivery or a payment, call your pharmacy. Its phone number is on its store page and on{" "}
            <Link href="/?view=orders" className="font-semibold underline">your order</Link>.
          </p>
          <p className="mt-2 leading-relaxed">For your account or the website, contact Lylac-One.</p>
        </section>
        <section>
          <h2 className="text-xl font-bold">I run a pharmacy</h2>
          <p className="mt-2 leading-relaxed">For joining, setting up your store or a question about billing, contact Lylac-One.</p>
        </section>
      </div>
      <section className="mt-10 rounded-2xl bg-accent p-6 md:p-8">
        <h2 className="text-xl font-bold">Reach Lylac-One</h2>
        <FactList names={["phone", "whatsapp", "email", "supportHours", "address"]} />
        <p className="mt-4 text-sm">
          We cannot tell you which medicine or dose to take. Ask your doctor or pharmacist. In an emergency, call 112.
        </p>
        <p className="mt-2 text-sm">
          Problem not solved? <Link href={BRAND_PAGES.grievance.path} className="font-semibold underline">Write to the grievance officer</Link>.
        </p>
      </section>
    </div>
  );
}
