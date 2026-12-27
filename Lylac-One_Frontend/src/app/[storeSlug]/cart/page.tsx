import { StoreCartPage } from "@/modules/store/components/StoreCartPage";
import { getT } from "@/i18n/server";

export async function generateMetadata() {
  const t = await getT();
  return { title: t("Cart"), robots: { index: false } };
}

export default function CartPage() {
  return <StoreCartPage />;
}
