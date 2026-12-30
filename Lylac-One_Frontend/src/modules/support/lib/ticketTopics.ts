import type { Audience, TicketTopic } from "../services/support.service";

type TopicChoice = { value: TicketTopic; label: string; audience: Audience[]; /** The help topic to read first. */ help?: string };

export const TICKET_TOPICS: TopicChoice[] = [
  { value: "ORDER", label: "An order", audience: ["CUSTOMER"], help: "ordering" },
  { value: "DELIVERY", label: "Delivery or pickup", audience: ["CUSTOMER"], help: "delivery-and-pickup" },
  { value: "RETURN", label: "A wrong, damaged or missing product", audience: ["CUSTOMER"], help: "returns" },
  { value: "PAYMENT", label: "Payment or a refund", audience: ["CUSTOMER"], help: "payment" },
  { value: "ACCOUNT", label: "My account or signing in", audience: ["CUSTOMER"], help: "account" },
  { value: "JOINING", label: "Joining Lylac-One", audience: ["PHARMACY"], help: "joining" },
  { value: "STORE_SETUP", label: "Setting up my store", audience: ["PHARMACY"], help: "running-your-store" },
  { value: "BILLING", label: "Billing, stock or reports", audience: ["PHARMACY"] },
  { value: "WEBSITE", label: "A problem with the website", audience: ["CUSTOMER", "PHARMACY"] },
  { value: "COMPLAINT", label: "A complaint that is not solved", audience: ["CUSTOMER", "PHARMACY"] },
  { value: "OTHER", label: "Something else", audience: ["CUSTOMER", "PHARMACY"] },
];

export const topicsFor = (audience: Audience) => TICKET_TOPICS.filter((topic) => topic.audience.includes(audience));

const ABOUT_AN_ORDER: TicketTopic[] = ["ORDER", "DELIVERY", "RETURN", "PAYMENT", "COMPLAINT"];

/** Whether the form asks for the pharmacy and the order number. */
export const asksForOrder = (audience: Audience, topic: string) => audience === "CUSTOMER" && (ABOUT_AN_ORDER as string[]).includes(topic);

/** What the address of /contact may fill in, from "Report a problem" on an order. */
export type TicketStart = { topic?: TicketTopic; orderNumber?: string; pharmacyName?: string };

type Query = Record<string, string | string[] | undefined>;

export function ticketStart(query: Query): TicketStart {
  const text = (key: string, max: number) => (typeof query[key] === "string" ? query[key].trim().slice(0, max) : "") || undefined;
  const topic = TICKET_TOPICS.find((choice) => choice.value === query.topic && choice.audience.includes("CUSTOMER"));
  const orderNumber = text("order", 20);
  return { topic: topic?.value, orderNumber: orderNumber && /^\d+$/.test(orderNumber) ? orderNumber : undefined, pharmacyName: text("pharmacy", 160) };
}

/** Where "Report a problem" on an order goes: the order is filled in, no personal detail is in the address. */
export const reportProblemHref = (order: { id: number | string | null | undefined; pharmacyName?: string | null }) => {
  const query = new URLSearchParams({ topic: "RETURN" });
  if (order.id != null) query.set("order", String(order.id));
  if (order.pharmacyName) query.set("pharmacy", order.pharmacyName);
  return `/contact?${query}#ticket`;
};
