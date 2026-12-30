import Image, { type StaticImageData } from "next/image";
import counterPicture from "../images/sale-counter.webp";
import ordersPicture from "../images/order-screen.webp";
import storePicture from "../images/store-page.webp";

const STOPS: { title: string; text: string; picture: StaticImageData; alt: string }[] = [
  {
    title: "Your store page",
    text: "Your name and colours, your products and your opening hours. You share one link with your customers.",
    picture: storePicture,
    alt: "A pharmacy's store page with its name, search box and categories",
  },
  {
    title: "Your order screen",
    text: "New, packed and delivered orders in one list, with the customer's name, phone number and amount.",
    picture: ordersPicture,
    alt: "The order screen: a list of orders with customer, value, date and status",
  },
  {
    title: "Your sale counter",
    text: "Find a medicine by name or barcode, sell strips or tablets, take the payment and print the GST bill.",
    picture: counterPicture,
    alt: "The sale counter with a bill of three products, their batches, GST and the payment",
  },
];

/** Three real screens of the product, filled with demo data. */
export function ProductTour() {
  return (
    <div>
      <ol className="space-y-12">
        {STOPS.map((stop, index) => (
          <li key={stop.title} className="grid items-center gap-6 md:grid-cols-5">
            <div className={`md:col-span-2 ${index % 2 ? "md:order-2" : ""}`}>
              <h3 className="text-xl font-bold">{stop.title}</h3>
              <p className="mt-2 leading-relaxed">{stop.text}</p>
            </div>
            <Image src={stop.picture} alt={stop.alt} sizes="(min-width: 768px) 60vw, 100vw" className="h-auto w-full rounded-xl border shadow-md md:col-span-3" />
          </li>
        ))}
      </ol>
      <p className="mt-6 text-sm">The pictures show Lylac-One with made-up demo data.</p>
    </div>
  );
}
