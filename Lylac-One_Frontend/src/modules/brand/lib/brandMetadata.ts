import type { Metadata } from "next";
import { requestOrigin } from "@/app/[storeSlug]/storeLoader";

/** Title, description and canonical address of one of Lylac-One's own pages. */
export async function brandMetadata({ title, description, path }: { title: string; description: string; path: string }): Promise<Metadata> {
  const fullTitle = `${title} | Lylac-One`;
  const url = `${await requestOrigin()}${path}`;
  return {
    title: fullTitle,
    description,
    alternates: { canonical: url },
    openGraph: { title: fullTitle, description, url, siteName: "Lylac-One", type: "website" },
  };
}
