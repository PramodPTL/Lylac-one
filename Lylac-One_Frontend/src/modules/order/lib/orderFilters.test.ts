import { describe, expect, it } from "vitest";
import { NO_ORDER_FILTERS, orderFilterParams, ordersHref, parseOrderFilters } from "./orderFilters";

const from = (query: string) => {
  const params = new URLSearchParams(query);
  return parseOrderFilters((key) => params.get(key));
};

describe("order history filters", () => {
  it("reads a status group and a pharmacy", () => {
    expect(from("view=orders&status=active&pharmacy=CITYCARE")).toEqual({ group: "active", pharmacy: "CITYCARE" });
  });

  it("drops values that are not valid", () => {
    expect(from("status=shipped&pharmacy=a b;c")).toEqual(NO_ORDER_FILTERS);
  });

  it("writes the address", () => {
    expect(ordersHref({ group: "cancelled", pharmacy: "" })).toBe("/?view=orders&status=cancelled");
    expect(ordersHref(NO_ORDER_FILTERS)).toBe("/?view=orders");
  });

  it("sends the group's statuses to the API", () => {
    expect(orderFilterParams({ group: "active", pharmacy: "GL" })).toEqual({
      status: "ORDERED,PROCESSED,OUT_FOR_DELIVERY,READY_FOR_PICKUP",
      pharmacy: "GL",
    });
    expect(orderFilterParams(NO_ORDER_FILTERS)).toEqual({ status: undefined, pharmacy: undefined });
  });
});
