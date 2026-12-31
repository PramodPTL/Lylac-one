import { HowItWorksTabs } from "@/modules/brand/components/HowItWorksTabs";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";

export const generateMetadata = () =>
  brandMetadata({
    title: "How it works",
    description: "How to order from your own pharmacy on Lylac-One, and how a pharmacy puts its store online.",
    path: BRAND_PAGES.howItWorks.path,
  });

export default function HowItWorksPage() {
  return (
    <div className="container py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight text-balance md:text-4xl">How Lylac-One works</h1>
      <p className="mt-3 max-w-2xl text-lg text-muted-foreground">
        You order from a pharmacy you know. The pharmacy packs the order, delivers it or keeps it ready for you.
      </p>
      <div className="mt-8"><HowItWorksTabs /></div>
    </div>
  );
}
