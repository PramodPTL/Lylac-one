import { CartPageFrame } from "@/modules/cart/components/CartPageFrame";
import { SharedCartPage } from "@/modules/cart/components/SharedCartPage";
import { getT } from "@/i18n/server";

export async function generateMetadata() {
  const t = await getT();
  return { title: t("Cart"), robots: { index: false } };
}

export default function CartPage() {
  return (
    <CartPageFrame>
      <SharedCartPage continueHref="/" checkoutHref="/checkout" />
    </CartPageFrame>
  );
}
