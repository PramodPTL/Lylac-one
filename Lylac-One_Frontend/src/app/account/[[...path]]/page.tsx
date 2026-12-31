import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { getT } from "@/i18n/server";
import { screenFromPath } from "@/lib/appNav";
import { MarketplaceApp } from "@/modules/marketplace/components/MarketplaceApp";

// The customer's own screens at real addresses (brand site plan, module 6.5): /account,
// /account/orders, /account/orders/<number> and the others in lib/appNav.ts.
type Props = { params: Promise<{ path?: string[] }> };

export async function generateMetadata(): Promise<Metadata> {
  const t = await getT();
  return { title: `${t("Account")} | Lylac-One`, robots: { index: false, follow: false } };
}

export default async function AccountPage({ params }: Props) {
  const { path = [] } = await params;
  if (!screenFromPath(["/account", ...path].join("/"))) notFound();
  return <MarketplaceApp />;
}
