import {
  activeProductRows, defaultSections, editorSections, isArranged, needsAttention, newSection, toEditorSection,
  SWITCHED_SECTIONS, toHomepageSection,
} from './storefront-sections';

const lists = { categoryIds: [40, 41], brandIds: [7], groupCodes: ['FEATURED_ITEM'] };
const settingsOf = (section: { configuration?: string | null }) => JSON.parse(section.configuration || '{}');

// Storefront plan R1 (§7): the home page editor.
describe('storefront sections', () => {
  it('starts an unarranged store from today\'s page, with its hero, offers and banners', () => {
    const saved = [
      {
        sectionType: 'BANNER', title: 'Winter', imageUrl: 'https://cdn.test/w.jpg',
        configuration: '{"ctaText":"Shop"}',
      },
      { sectionType: 'HERO', title: 'Welcome', configuration: '{"showCTA":false}' },
      { sectionType: 'OFFER', title: '10% on vitamins' },
    ];
    expect(isArranged(saved)).toBe(false);
    const sections = editorSections(saved);
    expect(sections.map(s => s.sectionType)).toEqual(
      ['HERO', 'OFFER', 'BANNER', 'CATEGORIES', 'PRODUCT_ROW', 'CATALOGUE', 'BUY_AGAIN', 'FEATURES', 'STORE_INFO']);
    expect(sections[0].title).toBe('Welcome');
    // a setting version 1 does not take is dropped, so the server accepts the save
    expect(sections[0].settings.showCTA).toBeUndefined();
    expect(sections[2].settings.ctaText).toBe('Shop');
    expect(sections[4].settings.source).toBe('FEATURED');
  });

  it('saves every section with settings version 1, dates and audience, in list order', () => {
    const row = { ...newSection('PRODUCT_ROW'), startsAt: '2027-01-10T09:00', audience: 'SIGNED_IN' as const };
    row.settings = { source: 'CATEGORY', categoryId: 40, brandId: 7, limit: 6 };
    const saved = toHomepageSection(row, 2);
    expect(saved.displayOrder).toBe(3);
    expect(settingsOf(saved)).toEqual(
      { v: 1, startsAt: '2027-01-10T09:00', audience: 'SIGNED_IN', source: 'CATEGORY', categoryId: 40, limit: 6 });
    expect(isArranged([saved])).toBe(true);
  });

  it('keeps a section type this screen does not know exactly as saved', () => {
    const future = { sectionType: 'SOMETHING_NEW', title: 'Kept', configuration: '{"v":3,"x":1}', active: false };
    const section = toEditorSection(future);
    expect(section.known).toBe(false);
    expect(toHomepageSection(section, 0)).toEqual({ ...future, displayOrder: 1 });
  });

  it('saves carousel slides and links without empty fields', () => {
    const carousel = newSection('BANNER_CAROUSEL');
    carousel.settings.slides = [
      {
        image: '/static/files/CITY/IMAGE/a.jpg', mobileImage: '', alt: 'Monsoon offers',
        title: '', text: '', ctaText: '',
        link: { type: 'CATEGORY', id: '40' },
      },
    ];
    expect(settingsOf(toHomepageSection(carousel, 0)).slides).toEqual([
      { image: '/static/files/CITY/IMAGE/a.jpg', alt: 'Monsoon offers', link: { type: 'CATEGORY', id: 40 } },
    ]);
  });

  it('marks sections that need attention', () => {
    const concerns = newSection('HEALTH_CONCERNS');
    expect(needsAttention(concerns, lists)).toEqual(['CHOOSE_CATEGORIES']);
    concerns.settings.categoryIds = [40, 99];
    expect(needsAttention(concerns, lists)).toEqual(['MISSING_CATEGORY']);

    const articles = newSection('ARTICLES');
    expect(needsAttention(articles, lists)).toEqual(['CHOOSE_ARTICLES']);
    articles.settings.articleIds = [7];
    expect(needsAttention(articles, lists)).toEqual([]);
    expect(SWITCHED_SECTIONS.get('ARTICLES')).toBe('articles');

    const row = newSection('PRODUCT_ROW');
    row.settings = { source: 'GROUP', groupCode: 'GONE', limit: 8 };
    expect(needsAttention(row, lists)).toEqual(['MISSING_GROUP']);

    const carousel = newSection('BANNER_CAROUSEL');
    carousel.settings.slides = [{ image: '/static/x.jpg', title: '', alt: '' }];
    expect(needsAttention(carousel, lists)).toEqual(['SLIDE_ALT', 'PHONE_PICTURE']);

    const offer = newSection('OFFER');
    expect(needsAttention(offer, lists)).toEqual(['OFFER_TITLE']);

    const dated = { ...newSection('BANNER'), startsAt: '2027-02-01T00:00', endsAt: '2027-01-01T00:00' };
    expect(needsAttention(dated, lists)).toEqual(['DATES']);
  });

  it('saves suggested search terms trimmed, without empty ones, and asks for at least one (R2)', () => {
    const terms = newSection('SEARCH_TERMS');
    expect(needsAttention(terms, lists)).toEqual(['NO_TERMS']);
    terms.settings.terms = ['  ORS ', '', 'Pain relief balm'];
    expect(needsAttention(terms, lists)).toEqual([]);
    expect(settingsOf(toHomepageSection(terms, 0))).toEqual({ v: 1, terms: ['ORS', 'Pain relief balm'] });
    const saved = toEditorSection(toHomepageSection(terms, 0));
    expect(saved.known).toBe(true);
    expect(saved.settings.terms).toEqual(['ORS', 'Pain relief balm']);
  });

  it('counts the product rows switched on', () => {
    const rows = [newSection('PRODUCT_ROW'), { ...newSection('PRODUCT_ROW'), active: false }, newSection('FAQ')];
    expect(activeProductRows(rows)).toBe(1);
    expect(defaultSections([]).length).toBe(7);
  });
});
