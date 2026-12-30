// What Lylac-One does for a pharmacy, by job. Public pages show only the features that are `live`
// (brand site plan, "Features to show as live"); the list follows docs/v2/build-status.md.
//
// Wording: "GST billing and reports", never "GST compliant" or "files your returns".

export type FeatureStatus = "live" | "planned";
export type Feature = { name: string; status: FeatureStatus };
export type FeatureGroup = { id: string; name: string; summary: string; features: Feature[] };

const live = (name: string): Feature => ({ name, status: "live" });
const planned = (name: string): Feature => ({ name, status: "planned" });

export const FEATURE_GROUPS: FeatureGroup[] = [
  {
    id: "sell-online",
    name: "Sell online",
    summary: "Your own store page, under your own name.",
    features: [
      live("Own store page"),
      live("Themes"),
      live("Home page sections you arrange"),
      live("Delivery and pickup"),
      live("Order tracking"),
    ],
  },
  {
    id: "counter-billing",
    name: "Bill at the counter",
    summary: "Find a medicine, bill it and print the invoice.",
    features: [
      live("Barcode and name search"),
      live("Sales in packs"),
      live("Returns"),
      live("Customer credit"),
      live("A4 and 80 mm invoices"),
      planned("Quotations"),
      planned("Offline billing"),
    ],
  },
  {
    id: "buy-and-stock",
    name: "Buy and stock",
    summary: "Know what you have, what is low and what expires soon.",
    features: [
      live("Purchase bills"),
      live("Suppliers"),
      live("Batches and expiry"),
      live("Stock counts"),
      live("Low stock"),
      live("Supplier returns"),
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
      live("Payments"),
      live("Cash and bank"),
      live("Daily closing"),
      live("Expenses"),
      live("Accounts"),
      live("Profit and loss"),
      planned("Bank statement matching"),
    ],
  },
  {
    id: "gst-and-reports",
    name: "GST billing and reports",
    summary: "GST on your bills, and the figures your accountant asks for.",
    features: [
      live("GST on bills"),
      live("GST reports"),
      live("Sales, purchase and stock reports"),
      live("Excel and PDF export"),
    ],
  },
  {
    id: "team",
    name: "Team",
    summary: "Give each person only the access they need.",
    features: [
      live("Staff roles"),
      live("Branches"),
      live("Activity log"),
      live("Data import"),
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
