import { describe, expect, it, vi } from "vitest";
import {
  PRESET_LOCATIONS,
  currentPosition,
  distanceKm,
  formatDistance,
  isPickedLocation,
  withDistances,
} from "./location";

const koramangala = PRESET_LOCATIONS[0];

describe("distanceKm", () => {
  it("is zero for the same place and about 5 km from Koramangala to MG Road", () => {
    expect(distanceKm(koramangala, koramangala)).toBe(0);
    const km = distanceKm(koramangala, { latitude: 12.9756, longitude: 77.6066 });
    expect(km).toBeGreaterThan(4);
    expect(km).toBeLessThan(6);
  });
});

describe("formatDistance", () => {
  it("uses metres under a kilometre and one decimal under ten", () => {
    expect(formatDistance(0.43)).toBe("430 m");
    expect(formatDistance(2.345)).toBe("2.3 km");
    expect(formatDistance(12.6)).toBe("13 km");
  });
});

describe("isPickedLocation", () => {
  it("accepts a saved location and rejects old string values", () => {
    expect(isPickedLocation(koramangala)).toBe(true);
    expect(isPickedLocation("Koramangala, Bengaluru")).toBe(false);
    expect(isPickedLocation({ label: "x", latitude: 120, longitude: 0 })).toBe(false);
  });
});

describe("withDistances", () => {
  it("labels and orders stores by distance, stores without coordinates last", () => {
    type Row = { code: string; latitude?: number; longitude?: number; distance?: string | null };
    const stores: Row[] = [
      { code: "NOCOORDS" },
      { code: "FAR", latitude: 12.9756, longitude: 77.6066 },
      { code: "NEAR", latitude: 12.9353, longitude: 77.6246 },
    ];
    const result = withDistances(stores, koramangala);
    expect(result.map((store) => store.code)).toEqual(["NEAR", "FAR", "NOCOORDS"]);
    expect(result[0].distance).toMatch(/m$/);
    expect(result[2]).not.toHaveProperty("distance");
  });

  it("leaves the list alone without a location", () => {
    const stores: { code: string; latitude?: number }[] = [{ code: "A" }];
    expect(withDistances(stores, null)).toBe(stores);
  });
});

describe("currentPosition", () => {
  it("resolves the browser's coordinates", async () => {
    vi.stubGlobal("navigator", {
      geolocation: {
        getCurrentPosition: (ok: PositionCallback) =>
          ok({ coords: { latitude: 12.93521234, longitude: 77.62451234 } } as GeolocationPosition),
      },
    });
    await expect(currentPosition()).resolves.toEqual({
      label: "Current location",
      latitude: 12.935212,
      longitude: 77.624512,
    });
    vi.unstubAllGlobals();
  });

  it("explains a refusal", async () => {
    vi.stubGlobal("navigator", {
      geolocation: {
        getCurrentPosition: (_ok: PositionCallback, fail: PositionErrorCallback) =>
          fail({ code: 1, PERMISSION_DENIED: 1 } as GeolocationPositionError),
      },
    });
    await expect(currentPosition()).rejects.toThrow("turned down");
    vi.unstubAllGlobals();
  });
});
