// What Lylac-One does for a pharmacy, by job. Public pages show only the features that are `live`
// (brand site plan, "Features to show as live"); the list follows docs/v2/build-status.md.
//
// Wording: "GST billing and reports", never "GST compliant" or "files your returns".

export type FeatureStatus = "live" | "planned";
/** `text` is one sentence for the feature pages: only what the product does today. */
export type Feature = { name: string; status: FeatureStatus; text?: string };
export type FeatureGroup = { id: string; name: string; summary: string; features: Feature[] };

const live = (name: string, text: string): Feature => ({ name, status: "live", text });
const planned = (name: string): Feature => ({ name, status: "planned" });

export const FEATURE_GROUPS: FeatureGroup[] = [
  {
    id: "sell-online",
    name: "Sell online",
    summary: "Your own store page, under your own name.",
    features: [
      live("Own store page", "Customers open your store at its own address, and see your name, logo and colours."),
      live("Themes", "Choose a look for your store and set your own colours."),
      live("Home page sections you arrange", "Choose which parts your home page shows, and in which order."),
      live("Delivery and pickup", "Set your charge, the amount for free delivery and a separate charge for a PIN code. Or offer pickup only."),
      live("Order tracking", "Customers see each step from placed to delivered. They can cancel until you start to prepare the order."),
    ],
  },
  {
    id: "counter-billing",
    name: "Bill at the counter",
    summary: "Find a medicine, bill it and print the invoice.",
    features: [
      live("Barcode and name search", "Scan the barcode, or search by name, brand, generic name or composition."),
      live("Sales in packs", "Sell a box, a strip or loose tablets. You decide which products may be sold loose."),
      live("Returns", "Take a product back against its bill and give a credit note. The product goes back on sale only after you check it."),
      live("Customer credit", "Let a customer pay later, up to a limit you set. It is off until you turn it on."),
      live("A4 and 80 mm invoices", "Get the invoice as a PDF for A4 paper or an 80 mm roll, and print it again when a customer asks."),
      planned("Quotations"),
      planned("Offline billing"),
    ],
  },
  {
    id: "buy-and-stock",
    name: "Buy and stock",
    summary: "Know what you have, what is low and what expires soon.",
    features: [
      live("Purchase bills", "Enter the supplier's bill with batches, expiry dates and free units. The stock goes up when you receive it."),
      live("Suppliers", "See the bills, payments and balance of each supplier in one statement."),
      live("Batches and expiry", "The batch that expires first is sold first. An expired batch cannot be sold."),
      live("Stock counts", "Count your shelves and correct the stock. A large difference needs approval."),
      live("Low stock", "See which products are running low, also while you bill."),
      live("Supplier returns", "Send expired or damaged stock back, and record the supplier's credit note."),
      planned("Purchase orders"),
      planned("Batch recall"),
      planned("Transfers between branches"),
    ],
  },
  {
    id: "money",
    name: "Money",
    summary: "See what came in, what went out and who owes you.",
    features: [
      live("Payments", "Record what customers pay you and what you pay suppliers, in full or in parts."),
      live("Cash and bank", "See the balance of each cash box and bank account, and record transfers between them."),
      live("Daily closing", "Count the cash at the end of the day. A difference is recorded as short or extra."),
      live("Expenses", "Record rent, electricity and other costs, and keep the bill with the entry."),
      live("Accounts", "Sales, purchases and payments go into your accounts by themselves. Your accountant can read the ledger and the trial balance."),
      live("Profit and loss", "See the profit of any period, for the whole business or for one branch."),
      planned("Bank statement matching"),
    ],
  },
  {
    id: "gst-and-reports",
    name: "GST billing and reports",
    summary: "GST on your bills, and the figures your accountant asks for.",
    features: [
      live("GST on bills", "Each bill shows the GST of every product, worked out from the rate you set."),
      live("GST reports", "See sales to businesses and to customers, credit notes, HSN totals and purchases. You or your accountant files the return."),
      live("Sales, purchase and stock reports", "See sales by day and by product, purchases by supplier, the stock you have and what it is worth."),
      live("Excel and PDF export", "Save a report as Excel, CSV or PDF, for yourself or for your accountant."),
    ],
  },
  {
    id: "team",
    name: "Team",
    summary: "Give each person only the access they need.",
    features: [
      live("Staff roles", "Start with Manager, Pharmacist and Cashier, or make a role of your own."),
      live("Branches", "Keep stock and bills apart for each branch, and see the whole business together."),
      live("Activity log", "See who changed what, and when. Nobody can edit the log."),
      live("Data import", "Bring in products, opening stock, customers, suppliers and balances from CSV files. A trial run shows mistakes first."),
      planned("SMS and WhatsApp alerts"),
    ],
  },
];

/** The groups with their live features only, for public pages. */
export function liveFeatureGroups(groups: FeatureGroup[] = FEATURE_GROUPS): FeatureGroup[] {
  return groups
    .map((group) => ({ ...group, features: group.features.filter((feature) => feature.status === "live") }))
    .filter((group) => group.features.length > 0);
}

export const featureGroup = (id: string): FeatureGroup | undefined => liveFeatureGroups().find((group) => group.id === id);

export const featureHref = (id: string) => `/for-pharmacies/features/${id}`;
