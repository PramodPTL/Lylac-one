// The plans on /for-pharmacies/pricing (brand site plan, module 7.2). These are EXAMPLES to design the
// page with: nobody has set a price. The page answers 404 and nothing links to it until `ready` is set
// for it in lib/brandPaths.ts. Before that, put in the real plans and set PLANS_ARE_EXAMPLES to false;
// a public build stops while it is still true (src/config/publicContent.ts).
import { featureGroup } from "./features";

export const PLANS_ARE_EXAMPLES = true;

export type Plan = {
  id: string;
  name: string;
  summary: string;
  /** Rupees a month, or null while there is no price. */
  monthlyPrice: number | null;
  /** Feature groups in the plan (content/features.ts). */
  groups: string[];
};

export const PLANS: Plan[] = [
  { id: "store", name: "Online store", summary: "For a pharmacy that keeps its own billing software.", monthlyPrice: null, groups: ["sell-online"] },
  {
    id: "store-and-counter",
    name: "Store and counter",
    summary: "For a pharmacy that wants online orders, billing and stock in one place.",
    monthlyPrice: null,
    groups: ["sell-online", "counter-billing", "buy-and-stock", "gst-and-reports"],
  },
  {
    id: "whole-pharmacy",
    name: "Whole pharmacy",
    summary: "For a pharmacy with staff, accounts or branches to look after.",
    monthlyPrice: null,
    groups: ["sell-online", "counter-billing", "buy-and-stock", "gst-and-reports", "money", "team"],
  },
];

/** The rows of the comparison table: each feature group and the plans that hold it. */
export const planRows = (plans: Plan[] = PLANS) =>
  [...new Set(plans.flatMap((plan) => plan.groups))].flatMap((id) => {
    const group = featureGroup(id);
    return group ? [{ group, included: plans.map((plan) => plan.groups.includes(id)) }] : [];
  });
