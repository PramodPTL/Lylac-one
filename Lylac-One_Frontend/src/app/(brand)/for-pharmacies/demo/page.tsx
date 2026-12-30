import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { DemoRequestForm } from "@/modules/support/components/DemoRequestForm";

export async function generateMetadata() {
  const b = await getBrandT();
  return brandMetadata({
    title: b("Request a demo"),
    description: b("See your pharmacy's online store, order screen and billing counter in a demo of Lylac-One."),
    path: BRAND_PAGES.demo.path,
  });
}

export default async function DemoPage() {
  const b = await getBrandT();
  return (
    <div className="container grid gap-10 py-10 md:grid-cols-2 md:py-16">
      <div>
        <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">{b("Request a demo")}</h1>
        <p className="mt-3 text-lg text-muted-foreground">{b("Leave your number. We call you to fix a time, and answer your questions.")}</p>
        <h2 className="mt-8 text-xl font-bold">{b("In the demo you see")}</h2>
        <ul className="mt-3 list-disc space-y-2 pl-5 leading-relaxed">
          <li>{b("a store page with a pharmacy's own name and colours")}</li>
          <li>{b("an online order, from the customer's phone to your order screen")}</li>
          <li>{b("a sale at the counter, with its GST bill")}</li>
        </ul>
      </div>
      <DemoRequestForm />
    </div>
  );
}
