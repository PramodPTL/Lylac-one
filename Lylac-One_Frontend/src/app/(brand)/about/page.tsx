import { headers } from "next/headers";
import { requestOrigin } from "@/app/[storeSlug]/storeLoader";
import { FactList } from "@/modules/brand/components/PolicyDocument";
import { ABOUT } from "@/modules/brand/content/about";
import { company } from "@/modules/brand/content/company";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { jsonLdText, nonceFromPolicy } from "@/modules/product/lib/productInfo";
import { organizationData } from "@/modules/seo/structuredData";

export async function generateMetadata() {
  const b = await getBrandT();
  return brandMetadata({ title: b("About"), description: b(ABOUT.intro), path: BRAND_PAGES.about.path });
}

export default async function AboutPage() {
  const nonce = nonceFromPolicy((await headers()).get("content-security-policy"));
  const b = await getBrandT();
  const data = organizationData(await requestOrigin(), company);
  return (
    <div className="container max-w-3xl py-10 md:py-16">
      <script type="application/ld+json" nonce={nonce} dangerouslySetInnerHTML={{ __html: jsonLdText(data) }} />
      <h1 className="text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{b(ABOUT.title)}</h1>
      <p className="mt-3 text-lg text-muted-foreground">{b(ABOUT.intro)}</p>
      {ABOUT.sections.map((section) => (
        <section key={section.heading} className="mt-8">
          <h2 className="text-xl font-bold">{b(section.heading)}</h2>
          <p className="mt-2 leading-relaxed">{b(section.text)}</p>
        </section>
      ))}
      <section className="mt-8">
        <h2 className="text-xl font-bold">{b("Company details")}</h2>
        <FactList b={b} names={["legalName", "address", "email", "phone"]} />
      </section>
    </div>
  );
}
