import { toPharmacyBody, toPharmacyForm, validGstRate, validHsnCode } from './pharmacy-details';

describe('pharmacy details form mapping', () => {
  it('fills the form from a read, empty values as blanks', () => {
    expect(toPharmacyForm({ saved: false, prescriptionRequired: false, drugSchedule: null, gstRate: null }))
      .toEqual({ prescriptionRequired: false, drugSchedule: '', composition: '', hsnCode: '', gstRate: '' });
    expect(toPharmacyForm({ saved: true, prescriptionRequired: true, drugSchedule: 'H1', composition: 'Azithromycin 500 mg',
      hsnCode: '30042019', gstRate: 12 }))
      .toEqual({ prescriptionRequired: true, drugSchedule: 'H1', composition: 'Azithromycin 500 mg',
        hsnCode: '30042019', gstRate: '12' });
    expect(toPharmacyForm(null).prescriptionRequired).toBe(false);
  });

  it('sends blanks as null and tidies values', () => {
    expect(toPharmacyBody({ prescriptionRequired: true, drugSchedule: ' h ', composition: '  ', hsnCode: '3004 20 19',
      gstRate: '5.5' }))
      .toEqual({ prescriptionRequired: true, drugSchedule: 'H', composition: null, hsnCode: '30042019', gstRate: 5.5 });
    expect(toPharmacyBody({ prescriptionRequired: false, drugSchedule: '', composition: '', hsnCode: '', gstRate: '' }))
      .toEqual({ prescriptionRequired: false, drugSchedule: null, composition: null, hsnCode: null, gstRate: null });
  });

  it('checks the GST rate and HSN code as the API does', () => {
    expect(validGstRate('')).toBe(true);
    expect(validGstRate('0')).toBe(true);
    expect(validGstRate('12.25')).toBe(true);
    expect(validGstRate('100')).toBe(true);
    expect(validGstRate('100.5')).toBe(false);
    expect(validGstRate('-1')).toBe(false);
    expect(validGstRate('5.555')).toBe(false);
    expect(validHsnCode('3004')).toBe(true);
    expect(validHsnCode('3004 20')).toBe(true);
    expect(validHsnCode('30042019')).toBe(true);
    expect(validHsnCode('30042')).toBe(false);
    expect(validHsnCode('ABCD')).toBe(false);
  });
});
