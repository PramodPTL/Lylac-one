import {
  incompleteDays, toBusinessHours, toDayRows, toSection, toSectionRow, toSocialFields, toSocialLinks, toTheme,
} from './storefront-settings';

describe('storefront settings', () => {
  it('shows every day and keeps unsaved days unset', () => {
    const rows = toDayRows([{ dayOfWeek: 2, openingTime: '09:00:00', closingTime: '21:30:00' }]);
    expect(rows.length).toBe(7);
    expect(rows[0].status).toBe('unset');
    expect(rows[1]).toEqual({ dayOfWeek: 2, status: 'open', openingTime: '09:00', closingTime: '21:30' });
  });

  it('sends only the days that were set', () => {
    const rows = toDayRows([{ dayOfWeek: 7, closed: true }, { dayOfWeek: 1, twentyFourHours: true }]);
    expect(toBusinessHours(rows)).toEqual([
      { dayOfWeek: 1, closed: false, twentyFourHours: true, openingTime: null, closingTime: null },
      { dayOfWeek: 7, closed: true, twentyFourHours: false, openingTime: null, closingTime: null },
    ]);
  });

  it('names open days without two different times', () => {
    const rows = toDayRows([]);
    rows[0].status = 'open';
    rows[1] = { dayOfWeek: 2, status: 'open', openingTime: '09:00', closingTime: '09:00' };
    expect(incompleteDays(rows)).toEqual([1, 2]);
  });

  it('keeps section settings the screen does not edit', () => {
    const row = toSectionRow({ sectionType: 'HERO', configuration: '{"showCTA":false,"ctaText":"Buy"}' });
    row.buttonText = 'Order now';
    expect(JSON.parse(toSection(row, 0).configuration)).toEqual({ showCTA: false, ctaText: 'Order now' });
  });

  it('turns feature lines into features and keeps their icons', () => {
    const row = toSectionRow({
      sectionType: 'FEATURES', configuration: '{"features":[{"title":"Fast","desc":"Same day","icon":"Truck"}]}',
    });
    expect(row.features).toBe('Fast | Same day');
    row.features = 'Fast | Today\n\nTrusted';
    expect(JSON.parse(toSection(row, 2).configuration).features).toEqual([
      { title: 'Fast', desc: 'Today', icon: 'Truck' }, { title: 'Trusted', desc: '', icon: 'Sparkles' },
    ]);
    expect(toSection(row, 2).displayOrder).toBe(3);
  });

  it('shows one address a platform and keeps links to platforms the page does not edit', () => {
    const loaded = [
      { platform: 'LINKEDIN', url: 'https://linkedin.com/shop', displayOrder: 1, active: true },
      { platform: 'instagram', url: 'https://instagram.com/shop', displayOrder: 2, active: false },
      { platform: 'YOUTUBE', url: 'https://youtube.com/@shop', displayOrder: 3, active: true },
    ];
    const fields = toSocialFields(loaded);
    expect(Object.entries(fields)).toEqual([
      ['FACEBOOK', ''], ['INSTAGRAM', 'https://instagram.com/shop'], ['TWITTER', ''],
      ['YOUTUBE', 'https://youtube.com/@shop'],
    ]);
    fields['FACEBOOK'] = ' https://facebook.com/shop ';
    fields['YOUTUBE'] = '';
    expect(toSocialLinks(loaded, fields)).toEqual([
      { platform: 'FACEBOOK', url: 'https://facebook.com/shop', displayOrder: 1, active: true },
      { platform: 'INSTAGRAM', url: 'https://instagram.com/shop', displayOrder: 2, active: false },
      { platform: 'LINKEDIN', url: 'https://linkedin.com/shop', displayOrder: 3, active: true },
    ]);
  });

  it('sends no theme when none was saved and nothing is set', () => {
    expect(toTheme(null, { primaryColor: '' })).toBeNull();
  });

  it('keeps theme values the screen does not edit and clears emptied ones', () => {
    expect(toTheme({ cardStyle: 'flat', primaryColor: '#000000' }, { primaryColor: '' }))
      .toEqual({ cardStyle: 'flat', primaryColor: null });
  });
});
