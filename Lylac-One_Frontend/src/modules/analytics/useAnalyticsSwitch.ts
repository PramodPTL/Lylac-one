"use client";

import { useEffect } from "react";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { setAnalyticsEnabled } from "./lib/events";

/** Follows the server's analytics switch; while it is off nothing is counted or sent. */
export function useAnalyticsSwitch() {
  const on = useStorefrontFeatures().analytics;
  useEffect(() => {
    setAnalyticsEnabled(on);
  }, [on]);
}
