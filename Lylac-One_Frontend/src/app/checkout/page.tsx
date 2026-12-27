import { CartPageFrame } from "@/modules/cart/components/CartPageFrame";
import { SharedCheckoutPage } from "@/modules/cart/components/SharedCheckoutPage";
import { getT } from "@/i18n/server";

export async function generateMetadata() {
  const t = await getT();
  return { title: t("Checkout"), robots: { index: false } };
}

export default function CheckoutPage() {
  return (
    <CartPageFrame>
      <SharedCheckoutPage cartHref="/cart" continueHref="/" />
    </CartPageFrame>
  );
}
