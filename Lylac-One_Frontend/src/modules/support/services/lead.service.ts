import api from "@/lib/api";

// A pharmacy asks for a demo (brand site plan, module 3.4). Only the platform admin reads it.

export type BestTime = "ANY" | "MORNING" | "AFTERNOON" | "EVENING";
export type DemoRequest = {
  name: string;
  pharmacyName: string;
  city: string;
  phone: string;
  bestTime: BestTime;
  /** The hidden field. People leave it empty; the API saves nothing when it is filled. */
  website: string;
};

export async function requestDemo(request: DemoRequest): Promise<void> {
  await api.post("/api/v1/leads", request);
}
