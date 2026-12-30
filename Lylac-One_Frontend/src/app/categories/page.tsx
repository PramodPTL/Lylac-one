import type { Metadata } from "next";
import { getT } from "@/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { MarketplaceApp } from "@/modules/marketplace/components/MarketplaceApp";

// The category screen at a real address (brand site plan, module 6.4).
export async function generateMetadata(): Promise<Metadata> {
  const t = await getT();
  return brandMetadata({ title: t("All Categories"), description: t("Browse medicines and health products by category on Lylac-One."), path: "/categories" });
}

export default function CategoriesPage() {
  return <MarketplaceApp />;
}
