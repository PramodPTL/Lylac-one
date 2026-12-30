// What's new for pharmacies, on /updates (brand site plan, module 8.3), newest first. Add an entry
// when a change a pharmacy notices is on main: one plain sentence or two, nothing that is only planned.

export type Update = { date: string; title: string; text: string };

export const UPDATES: Update[] = [
  { date: "2026-12-31", title: "Be found on Lylac-One", text: "You decide whether Lylac-One lists your pharmacy. Turn it on in Settings, and customers can find your store by city and your products in one search." },
  { date: "2026-12-29", title: "Online orders in whole packs", text: "Customers order whole packs online, and your stock goes down by the same amount. Loose tablets are sold at the counter only." },
  { date: "2026-12-29", title: "Your own colours in the admin", text: "Pick a theme for your admin screens." },
  { date: "2026-12-27", title: "A faster sale counter", text: "Find a medicine by barcode, brand or generic name, sell it by the pack, and finish the bill with the keyboard alone. An open bill stays when the page is loaded again." },
  { date: "2026-12-27", title: "Five languages", text: "Your store and your admin can be read in English, Hindi, Gujarati, Kannada and Punjabi." },
  { date: "2026-12-26", title: "Prices and stock in the product list", text: "Change a price or the stock of a product without opening it." },
  { date: "2026-12-26", title: "See your store before you save", text: "A preview shows your new logo, texts and look before customers see them." },
  { date: "2026-12-23", title: "Customers cancel and order again", text: "A customer can cancel an order until you start to prepare it, and can order the same products again." },
];
