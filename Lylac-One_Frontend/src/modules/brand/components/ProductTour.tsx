import Image, { type StaticImageData } from "next/image";
import { brandMsg } from "../i18n/brandTexts";
import { getBrandT } from "../i18n/server";
import counterPicture from "../images/sale-counter.webp";
import ordersPicture from "../images/order-screen.webp";
import storePicture from "../images/store-page.webp";

/** `group` is the feature group (content/features.ts) whose page shows the picture too. */
export const TOUR_STOPS: { group: string; title: string; text: string; picture: StaticImageData; alt: string }[] = [
  {
    group: "sell-online",
    title: brandMsg("Your store page"),
    text: brandMsg("Your name and colours, your products and your opening hours. You share one link with your customers."),
    picture: storePicture,
    alt: brandMsg("A pharmacy's store page with its name, search box and categories"),
  },
  {
    group: "sell-online",
    title: brandMsg("Your order screen"),
    text: brandMsg("New, packed and delivered orders in one list, with the customer's name, phone number and amount."),
    picture: ordersPicture,
    alt: brandMsg("The order screen: a list of orders with customer, value, date and status"),
  },
  {
    group: "counter-billing",
    title: brandMsg("Your sale counter"),
    text: brandMsg("Find a medicine by name or barcode, sell strips or tablets, take the payment and print the GST bill."),
    picture: counterPicture,
    alt: brandMsg("The sale counter with a bill of three products, their batches, GST and the payment"),
  },
];

/** Three real screens of the product, filled with demo data. */
export async function ProductTour() {
  const b = await getBrandT();
  return (
    <div>
      <ol className="space-y-12">
        {TOUR_STOPS.map((stop, index) => (
          <li key={stop.title} className="grid items-center gap-6 md:grid-cols-5">
            <div className={`md:col-span-2 ${index % 2 ? "md:order-2" : ""}`}>
              <h3 className="text-xl font-bold">{b(stop.title)}</h3>
              <p className="mt-2 leading-relaxed">{b(stop.text)}</p>
            </div>
            <Image src={stop.picture} alt={b(stop.alt)} sizes="(min-width: 768px) 60vw, 100vw" className="h-auto w-full rounded-xl border shadow-md md:col-span-3" />
          </li>
        ))}
      </ol>
      <p className="mt-6 text-sm">{b("The pictures show Lylac-One with made-up demo data.")}</p>
    </div>
  );
}
