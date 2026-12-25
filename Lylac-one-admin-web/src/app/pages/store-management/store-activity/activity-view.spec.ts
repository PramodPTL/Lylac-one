import { clickRate, sectionLabel, sortSections } from './activity-view';

describe('storefront activity helpers', () => {
  const saved = [
    { id: 12, sectionType: 'BANNER_CAROUSEL', title: 'Monsoon offers' },
    { id: 14, sectionType: 'FAQ', title: null },
  ];
  const names = new Map([['BANNER_CAROUSEL', 'Banner carousel'], ['FAQ', 'Questions']]);
  const typeName = (type: string) => names.get(type) || type;

  it('names sections and slides from the saved page', () => {
    expect(sectionLabel('12:1', saved, typeName)).toBe('Banner carousel: Monsoon offers, slide 2');
    expect(sectionLabel('14', saved, typeName)).toBe('Questions');
    expect(sectionLabel('99', saved, typeName)).toBe('99');
  });

  it('works out the click rate and orders sections', () => {
    expect(clickRate({ section: '12', seen: 200, clicks: 3 })).toBe(1.5);
    expect(clickRate({ section: '12', seen: 0, clicks: 0 })).toBeNull();
    const sorted = sortSections([
      { section: 'a', seen: 50, clicks: 0 },
      { section: 'b', seen: 10, clicks: 2 },
      { section: 'c', seen: 80, clicks: 0 },
    ]);
    expect(sorted.map(s => s.section)).toEqual(['b', 'c', 'a']);
  });
});
