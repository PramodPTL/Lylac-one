import { CartPageFrame } from "@/modules/cart/components/CartPageFrame";
import { SharedCheckoutPage } from "@/modules/cart/components/SharedCheckoutPage";

export const metadata = { title: "Checkout", robots: { index: false } };

export default function CheckoutPage() {
  return (
    <CartPageFrame>
      <SharedCheckoutPage cartHref="/cart" continueHref="/" />
    </CartPageFrame>
  );
}
