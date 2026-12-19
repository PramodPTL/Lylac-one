/**
 * Shapes for the store delivery settings screen (ADR 0020).
 * They match GET and PUT /api/v1/private/store/{code}/delivery.
 */
export interface DeliveryConfig {
  deliveryEnabled: boolean;
  pickupEnabled: boolean;
  deliveryRadiusKm: number | null;
  deliveryCharge: number | null;
  minimumOrderAmount: number | null;
  freeDeliveryAbove: number | null;
  estimatedDeliveryMin: number | null;
  estimatedDeliveryMax: number | null;
  sameDayDelivery: boolean;
  expressDelivery: boolean;
}

export interface DeliveryZone {
  zoneName: string;
  postalCode: string;
  deliveryCharge: number | null;
  minimumOrderAmount: number | null;
  freeDeliveryAbove: number | null;
  estimatedDeliveryMin: number | null;
  estimatedDeliveryMax: number | null;
  active: boolean;
}

export interface DeliverySettings {
  deliveryConfig: DeliveryConfig;
  deliveryZones: DeliveryZone[];
}

export const EMPTY_CONFIG: DeliveryConfig = {
  deliveryEnabled: true,
  pickupEnabled: true,
  deliveryRadiusKm: null,
  deliveryCharge: null,
  minimumOrderAmount: null,
  freeDeliveryAbove: null,
  estimatedDeliveryMin: null,
  estimatedDeliveryMax: null,
  sameDayDelivery: false,
  expressDelivery: false,
};

export const EMPTY_ZONE: DeliveryZone = {
  zoneName: '',
  postalCode: '',
  deliveryCharge: null,
  minimumOrderAmount: null,
  freeDeliveryAbove: null,
  estimatedDeliveryMin: null,
  estimatedDeliveryMax: null,
  active: true,
};

/** An empty field means "not set", so it goes to the API as null, never as 0. */
function toNumber(value: any): number | null {
  if (value === null || value === undefined || `${value}`.trim() === '') {
    return null;
  }
  const n = Number(value);
  return Number.isFinite(n) ? n : null;
}

function toInteger(value: any): number | null {
  const n = toNumber(value);
  return n === null ? null : Math.trunc(n);
}

/** Turns the screen's form value into the body the API expects. */
export function toDeliverySettingsBody(formValue: any): DeliverySettings {
  const c = formValue?.deliveryConfig || {};
  const zones: any[] = formValue?.deliveryZones || [];
  return {
    deliveryConfig: {
      deliveryEnabled: !!c.deliveryEnabled,
      pickupEnabled: !!c.pickupEnabled,
      deliveryRadiusKm: toNumber(c.deliveryRadiusKm),
      deliveryCharge: toNumber(c.deliveryCharge),
      minimumOrderAmount: toNumber(c.minimumOrderAmount),
      freeDeliveryAbove: toNumber(c.freeDeliveryAbove),
      estimatedDeliveryMin: toInteger(c.estimatedDeliveryMin),
      estimatedDeliveryMax: toInteger(c.estimatedDeliveryMax),
      sameDayDelivery: !!c.sameDayDelivery,
      expressDelivery: !!c.expressDelivery,
    },
    deliveryZones: zones.map(z => ({
      zoneName: `${z.zoneName || ''}`.trim(),
      postalCode: `${z.postalCode || ''}`.replace(/\s+/g, '').toUpperCase(),
      deliveryCharge: toNumber(z.deliveryCharge),
      minimumOrderAmount: toNumber(z.minimumOrderAmount),
      freeDeliveryAbove: toNumber(z.freeDeliveryAbove),
      estimatedDeliveryMin: toInteger(z.estimatedDeliveryMin),
      estimatedDeliveryMax: toInteger(z.estimatedDeliveryMax),
      active: !!z.active,
    })),
  };
}

/** PIN codes that appear in more than one zone, as the API would refuse them. */
export function duplicatePostalCodes(zones: { postalCode: string }[]): string[] {
  const seen = new Set<string>();
  const dupes = new Set<string>();
  for (const z of zones) {
    const code = `${z.postalCode || ''}`.replace(/\s+/g, '').toUpperCase();
    if (!code) {
      continue;
    }
    if (seen.has(code)) {
      dupes.add(code);
    }
    seen.add(code);
  }
  return Array.from(dupes);
}
