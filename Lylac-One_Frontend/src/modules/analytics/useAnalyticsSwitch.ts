"use client";

import { useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { setAnalyticsEnabled } from "./lib/events";

/**
 * Follows the server's analytics switch once the server has answered; until then events wait,
 * and they are dropped if the switch is off.
 */
export function useAnalyticsSwitch() {
  const query = useQuery({ queryKey: ["storefront-features"], queryFn: getStorefrontFeatures, staleTime: 5 * 60_000 });
  const answered = query.data !== undefined;
  const on = query.data?.analytics === true;
  useEffect(() => {
    if (answered) setAnalyticsEnabled(on);
  }, [answered, on]);
}
