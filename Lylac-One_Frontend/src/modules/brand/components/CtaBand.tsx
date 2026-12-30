import Link from "next/link";
import { Button } from "@/components/ui/button";
import { BRAND_PAGES } from "../lib/brandPaths";

/** The page's one main button again, on a band of its own. */
export function CtaBand({ title, text }: { title: string; text: string }) {
  return (
    <section className="bg-accent">
      <div className="container flex flex-col items-start gap-5 py-10 md:flex-row md:items-center md:justify-between">
        <div>
          <h2 className="text-2xl font-bold text-balance">{title}</h2>
          <p className="mt-1 max-w-2xl">{text}</p>
        </div>
        <Button asChild className="h-12 rounded-full px-7 text-base">
          <Link href={BRAND_PAGES.demo.path}>Request a demo</Link>
        </Button>
      </div>
    </section>
  );
}
