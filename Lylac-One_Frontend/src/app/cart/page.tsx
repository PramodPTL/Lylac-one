import { CartPageFrame } from "@/modules/cart/components/CartPageFrame";
import { SharedCartPage } from "@/modules/cart/components/SharedCartPage";

export const metadata = { title: "Cart", robots: { index: false } };

export default function CartPage() {
  return (
    <CartPageFrame>
      <SharedCartPage continueHref="/" checkoutHref="/checkout" />
    </CartPageFrame>
  );
}
