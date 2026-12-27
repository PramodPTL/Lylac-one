import { msg } from "@/i18n/translate";

// The customer's chosen location for the marketplace home (plan module 2.8, ADR 0014).
// Coordinates go to GET /api/v1/nearbyStore as latitude and longitude, by name.

export interface PickedLocation {
  label: string;
  latitude: number;
  longitude: number;
}

export const LOCATION_STORAGE_KEY = "lylac-location";

// Approximate centres of the areas offered in the location picker.
export const PRESET_LOCATIONS: PickedLocation[] = [
  { label: "Koramangala, Bengaluru", latitude: 12.9352, longitude: 77.6245 },
  { label: "Indiranagar, Bengaluru", latitude: 12.9784, longitude: 77.6408 },
  { label: "HSR Layout, Bengaluru", latitude: 12.9116, longitude: 77.6474 },
  { label: "Whitefield, Bengaluru", latitude: 12.9698, longitude: 77.75 },
  { label: "MG Road, Bengaluru", latitude: 12.9756, longitude: 77.6066 },
  { label: "Bellandur, Bengaluru", latitude: 12.9304, longitude: 77.6784 },
];

export function isPickedLocation(value: unknown): value is PickedLocation {
  if (!value || typeof value !== "object") return false;
  const { label, latitude, longitude } = value as Record<string, unknown>;
  return (
    typeof label === "string" &&
    typeof latitude === "number" &&
    typeof longitude === "number" &&
    Math.abs(latitude) <= 90 &&
    Math.abs(longitude) <= 180
  );
}

/** Great-circle distance in kilometres. */
export function distanceKm(
  from: { latitude: number; longitude: number },
  to: { latitude: number; longitude: number },
): number {
  const radians = (degrees: number) => (degrees * Math.PI) / 180;
  const dLat = radians(to.latitude - from.latitude);
  const dLon = radians(to.longitude - from.longitude);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(radians(from.latitude)) * Math.cos(radians(to.latitude)) * Math.sin(dLon / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

export function formatDistance(km: number): string {
  if (km < 1) return `${Math.max(10, Math.round((km * 1000) / 10) * 10)} m`;
  return `${km < 10 ? km.toFixed(1) : Math.round(km)} km`;
}

/**
 * Adds a distance label to each store that has coordinates and orders them nearest first.
 * Stores without coordinates keep their order after the others and get no label.
 */
export function withDistances<T extends { latitude?: number; longitude?: number; distance?: string | null }>(
  stores: T[],
  location: PickedLocation | null,
): T[] {
  if (!location) return stores;
  const measured = stores.map((store, index) => {
    const km =
      typeof store.latitude === "number" && typeof store.longitude === "number"
        ? distanceKm(location, { latitude: store.latitude, longitude: store.longitude })
        : null;
    return { store: km === null ? store : { ...store, distance: formatDistance(km) }, km, index };
  });
  return measured
    .sort((a, b) => {
      if (a.km === null && b.km === null) return a.index - b.index;
      if (a.km === null) return 1;
      if (b.km === null) return -1;
      return a.km - b.km;
    })
    .map((entry) => entry.store);
}

/** Each store's distance from the location as a label, keeping the order the stores came in. */
export function withDistanceLabels<T extends { latitude?: number; longitude?: number; distance?: string | null }>(
  stores: T[],
  location: PickedLocation | null,
): T[] {
  if (!location) return stores;
  return stores.map((store) =>
    typeof store.latitude === "number" && typeof store.longitude === "number"
      ? { ...store, distance: formatDistance(distanceKm(location, { latitude: store.latitude, longitude: store.longitude })) }
      : store,
  );
}

/** Asks the browser for the device's position. Rejects with a message the user can read. */
export function currentPosition(): Promise<PickedLocation> {
  return new Promise((resolve, reject) => {
    if (typeof navigator === "undefined" || !navigator.geolocation) {
      reject(new Error(msg("This browser cannot share your location. Pick an area instead.")));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) =>
        resolve({
          label: msg("Current location"),
          latitude: Number(position.coords.latitude.toFixed(6)),
          longitude: Number(position.coords.longitude.toFixed(6)),
        }),
      (error) =>
        reject(
          new Error(
            error.code === error.PERMISSION_DENIED
              ? msg("Location access was turned down. Pick an area instead.")
              : msg("Your location could not be found. Pick an area instead."),
          ),
        ),
      { enableHighAccuracy: false, timeout: 10000, maximumAge: 300000 },
    );
  });
}
