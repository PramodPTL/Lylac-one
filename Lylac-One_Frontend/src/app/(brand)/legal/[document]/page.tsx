import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { PolicyDocument } from "@/modules/brand/components/PolicyDocument";
import { legalDocument } from "@/modules/brand/content/legal/documents";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";

type Props = { params: Promise<{ document: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const document = legalDocument((await params).document);
  if (!document) return { title: "Page not found | Lylac-One" };
  return brandMetadata({ title: document.title, description: document.summary, path: `/legal/${document.slug}` });
}

export default async function LegalPage({ params }: Props) {
  const document = legalDocument((await params).document);
  if (!document) notFound();
  return <PolicyDocument document={document} b={await getBrandT()} />;
}
