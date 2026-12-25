import { toFeatures } from './storefront-features';

describe('storefront features', () => {
  it('counts only a literal true as on', () => {
    expect(toFeatures({ offers: true, reviews: 'true', articles: 1 })).toEqual(
      { offers: true, reviews: false, articles: false, analytics: false });
    expect(toFeatures(null)).toEqual({ offers: false, reviews: false, articles: false, analytics: false });
  });
});
