// Recently visited shops (ADR 0025). The API takes its targets from the body and `codes`, and
// ignores the `?store=` that lib/api.ts adds.
import api, { fixImageUrl } from "@/lib/api";
import type { ReadableEntityList, ReadableShopCard, ReadableShopHistory, ShopInteractionRequest } from "@/types/api";

const HISTORY = "/api/v1/auth/customer/shop-history";

const withLogo = <T extends { logo?: string | null }>(shop: T): T => ({ ...shop, logo: fixImageUrl(shop.logo) });

export async function trackInteraction(
  storeCode: string,
  interactionType: ShopInteractionRequest["interactionType"],
): Promise<void> {
  const body: ShopInteractionRequest = { storeCode, interactionType };
  await api.post(`${HISTORY}/interactions`, body);
}

/** `page` starts at 0. */
export async function listShopHistory(page: number, count: number): Promise<ReadableEntityList<ReadableShopHistory>> {
  const { data } = await api.get<ReadableEntityList<ReadableShopHistory>>(HISTORY, { params: { page, count } });
  return { ...data, items: (data.items ?? []).map(withLogo) };
}

/** The public cards of a guest's shops. Throws on an unexpected body, so nothing is pruned from it. */
export async function getShopCards(codes: string[]): Promise<ReadableShopCard[]> {
  const { data } = await api.get<ReadableShopCard[]>("/api/v1/shop-history/stores", {
    params: { codes: codes.join(",") },
  });
  if (!Array.isArray(data) || data.some((card) => typeof card?.storeCode !== "string")) {
    throw new Error("Unexpected answer for shop cards");
  }
  return data.map(withLogo);
}
