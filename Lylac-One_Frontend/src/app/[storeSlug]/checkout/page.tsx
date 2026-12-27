import { StoreCheckoutPage } from "@/modules/store/components/StoreCheckoutPage";
import { getT } from "@/i18n/server";

export async function generateMetadata() {
  const t = await getT();
  return { title: t("Checkout"), robots: { index: false } };
}

export default function CheckoutPage() {
  return <StoreCheckoutPage />;
}
