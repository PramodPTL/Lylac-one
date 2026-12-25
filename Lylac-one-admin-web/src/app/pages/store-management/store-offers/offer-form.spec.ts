import { indiaMinute, offerProblem, toOfferBody, usesLabel, workedExample } from './offer-form';

describe('offer form', () => {
  const valid = {
    code: ' winter10 ', title: 'Winter care', terms: '', kind: 'PERCENT', value: 10, minOrder: '',
    maxDiscount: '100', startsAt: '2027-01-01T00:00', endsAt: '2027-01-31T23:59', totalLimit: '',
    customerLimit: '1', categoryIds: ['5'], status: 'ACTIVE',
  };

  it('builds the API body with the code in capitals and empty amounts as null', () => {
    const body = toOfferBody(valid);
    expect(body.code).toBe('WINTER10');
    expect(body.terms).toBeNull();
    expect(body.minOrder).toBeNull();
    expect(body.maxDiscount).toBe(100);
    expect(body.totalLimit).toBeNull();
    expect(body.customerLimit).toBe(1);
    expect(body.categoryIds).toEqual([5]);
  });

  it('drops the maximum discount for a flat offer', () => {
    expect(toOfferBody({ ...valid, kind: 'FLAT', value: 50 }).maxDiscount).toBeNull();
  });

  it('names the first problem', () => {
    expect(offerProblem(toOfferBody(valid))).toBeNull();
    expect(offerProblem(toOfferBody({ ...valid, code: 'a b' }))).toBe('OFFERS.RULE_CODE');
    expect(offerProblem(toOfferBody({ ...valid, value: 95 }))).toBe('OFFERS.RULE_PERCENT');
    expect(offerProblem(toOfferBody({ ...valid, value: 10.555 }))).toBe('OFFERS.RULE_VALUE');
    expect(offerProblem(toOfferBody({ ...valid, endsAt: '2026-12-31T00:00' }))).toBe('OFFERS.RULE_DATES');
    expect(offerProblem(toOfferBody({ ...valid, customerLimit: '0' }))).toBe('OFFERS.RULE_LIMITS');
  });

  it('works an example the way the server does', () => {
    expect(workedExample({ kind: 'PERCENT', value: 10, minOrder: null, maxDiscount: null }))
      .toEqual({ cart: 1000, qualifies: true, discount: 100, pays: 900 });
    expect(workedExample({ kind: 'PERCENT', value: 30, minOrder: 500, maxDiscount: 120 }))
      .toEqual({ cart: 500, qualifies: true, discount: 120, pays: 380 });
    expect(workedExample({ kind: 'FLAT', value: 1500, minOrder: null, maxDiscount: null }))
      .toEqual({ cart: 1000, qualifies: true, discount: 1000, pays: 0 });
    expect(workedExample({ kind: 'PERCENT', value: 0, minOrder: null, maxDiscount: null })).toBeNull();
  });

  it('writes minutes in India time and uses against the limit', () => {
    expect(indiaMinute(new Date('2027-01-01T00:00:00Z'))).toBe('2027-01-01T05:30');
    expect(usesLabel({ usedCount: 3, totalLimit: 10 } as any)).toBe('3 / 10');
    expect(usesLabel({ usedCount: 3 } as any)).toBe('3');
  });
});
