import api from "@/lib/api";
import type {
  PersistableCommunicationPreferences,
  ReadableCommunicationPreferences,
  ReadableOrderEventList,
} from "@/types/api";

// GET /api/v1/auth/customer/order-events: every status change of the customer's orders in the
// last 90 days, newest first (customer frontend 5.2, N1).
export async function listOrderEvents(page = 0, count = 20): Promise<ReadableOrderEventList> {
  const { data } = await api.get<ReadableOrderEventList>("/api/v1/auth/customer/order-events", { params: { page, count } });
  return { ...data, items: data?.items || [] };
}

// GET and PUT /api/v1/auth/customer/preferences: promotional e-mail choices (5.4, D11).
export async function getPreferences(): Promise<ReadableCommunicationPreferences> {
  const { data } = await api.get<ReadableCommunicationPreferences>("/api/v1/auth/customer/preferences");
  return data;
}

export async function savePreferences(body: PersistableCommunicationPreferences): Promise<ReadableCommunicationPreferences> {
  const { data } = await api.put<ReadableCommunicationPreferences>("/api/v1/auth/customer/preferences", body);
  return data;
}
