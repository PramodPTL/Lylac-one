import { duplicatePostalCodes, toDeliverySettingsBody } from './delivery-settings';

describe('delivery settings form mapping', () => {
  it('sends empty amounts as null and tidies zones', () => {
    const body = toDeliverySettingsBody({
      deliveryConfig: {
        deliveryEnabled: true, pickupEnabled: false, deliveryCharge: '40',
        minimumOrderAmount: '', freeDeliveryAbove: null,
        estimatedDeliveryMin: '30.7', estimatedDeliveryMax: 90,
        sameDayDelivery: true, expressDelivery: false, deliveryRadiusKm: '',
      },
      deliveryZones: [
        { zoneName: '  Kothrud ', postalCode: '411 038', deliveryCharge: '', active: true },
      ],
    });
    expect(body.deliveryConfig.deliveryCharge).toBe(40);
    expect(body.deliveryConfig.minimumOrderAmount).toBeNull();
    expect(body.deliveryConfig.freeDeliveryAbove).toBeNull();
    expect(body.deliveryConfig.deliveryRadiusKm).toBeNull();
    expect(body.deliveryConfig.estimatedDeliveryMin).toBe(30);
    expect(body.deliveryConfig.pickupEnabled).toBe(false);
    expect(body.deliveryZones[0].zoneName).toBe('Kothrud');
    expect(body.deliveryZones[0].postalCode).toBe('411038');
    expect(body.deliveryZones[0].deliveryCharge).toBeNull();
  });

  it('finds repeated PIN codes however they are typed', () => {
    expect(duplicatePostalCodes([
      { postalCode: '411038' }, { postalCode: '411 038' }, { postalCode: '411001' }, { postalCode: '' },
    ])).toEqual(['411038']);
    expect(duplicatePostalCodes([{ postalCode: '411038' }])).toEqual([]);
  });
});
