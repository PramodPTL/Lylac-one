import api, { isApiError } from "@/lib/api";

// Support tickets (brand site plan, module 4.4). The phone number goes in the body, never in an address.

export type Audience = "CUSTOMER" | "PHARMACY";
export type TicketTopic =
  | "ORDER" | "DELIVERY" | "PAYMENT" | "RETURN" | "ACCOUNT" | "WEBSITE"
  | "JOINING" | "STORE_SETUP" | "BILLING" | "COMPLAINT" | "OTHER";
export type TicketStatus = "NEW" | "IN_PROGRESS" | "WAITING" | "RESOLVED";

export type TicketDraft = {
  audience: Audience;
  topic: TicketTopic | "";
  name: string;
  phone: string;
  email: string;
  pharmacyName: string;
  orderNumber: string;
  message: string;
  /** The hidden field. The API saves nothing when it is filled. */
  website: string;
};

/** PublicSupportTicket. */
export type PublicTicket = {
  number: string;
  topic: TicketTopic;
  status: TicketStatus;
  createdAt: string;
  updatedAt: string;
  replies: { message: string; createdAt: string }[];
};

/** Sends the ticket and gives its number. */
export async function sendTicket(draft: TicketDraft): Promise<string> {
  const { data } = await api.post<{ number: string }>("/api/v1/support/tickets", draft);
  return data.number;
}

/** The ticket, or null when no ticket has this number and phone. */
export async function findTicket(number: string, phone: string): Promise<PublicTicket | null> {
  try {
    const { data } = await api.post<PublicTicket>("/api/v1/support/tickets/lookup", { number, phone });
    return { ...data, replies: data.replies ?? [] };
  } catch (error) {
    if (isApiError(error) && error.status === 404) return null;
    throw error;
  }
}
