/**
 * The home page editor's sections (storefront plan R1, §7): what each type takes, the default
 * layout, how a saved section becomes an editable one and back, and what needs attention.
 * Saved sections carry settings version 1 ("v": 1), which tells the storefront the page is arranged.
 */
import { HomepageSection } from './storefront-settings';

export type Audience = 'ALL' | 'GUEST' | 'SIGNED_IN';

export interface EditorSection {
  /** Stable id for the list while editing. */
  uid: number;
  sectionType: string;
  title: string;
  subtitle: string;
  imageUrl: string;
  active: boolean;
  /** India time, as 2027-01-10T09:00, or empty. */
  startsAt: string;
  endsAt: string;
  audience: Audience;
  /** The type's own settings (no v, dates or audience). */
  settings: Record<string, any>;
  /** False for a type this screen does not know: it is kept exactly as saved and cannot be edited. */
  known: boolean;
  original?: HomepageSection;
}

export interface SectionType {
  type: string;
  /** Settings keys this type takes beyond v, dates and audience (the server's list). */
  keys: string[];
  /** Whether the type uses the section's title, subtitle and picture fields. */
  title: boolean;
  subtitle: boolean;
  image: boolean;
  defaults: () => Record<string, any>;
}

/** Section types that stay out of the library until their switched feature is on (ADR 0044). */
export const SWITCHED_SECTIONS = new Map<string, 'offers' | 'reviews' | 'articles'>([
  ['OFFERS', 'offers'],
  ['REVIEWS', 'reviews'],
  ['ARTICLES', 'articles'],
]);

export const QUICK_ACTIONS = ['WHATSAPP', 'CALL', 'BUY_AGAIN', 'CATEGORIES', 'OFFERS', 'ORDERS'];
export const ROW_SOURCES = ['FEATURED', 'GROUP', 'BEST_SELLERS', 'BRAND', 'NEWEST', 'CATEGORY'];
/** Sources the promotion guard filters: prescription, scheduled and unclassified products are left out. */
export const GUARDED_SOURCES = ['FEATURED', 'GROUP', 'BEST_SELLERS', 'BRAND'];
export const STORE_INFO_PARTS = ['about', 'contact', 'hours', 'licences', 'policies'];
export const LINK_TYPES = ['', 'PRODUCT', 'CATEGORY', 'BRAND', 'OFFERS', 'ABOUT', 'SEARCH', 'CALL', 'WHATSAPP'];
export const PRODUCT_ROWS_MAX = 8;
export const SLIDES_MAX = 8;
export const FAQ_MAX = 20;
/** Suggested search terms: 1 to 6, each up to 40 characters (the server's rule). */
export const TERMS_MAX = 6;
export const TERM_LENGTH = 40;

export const emptySlide = (): Record<string, any> =>
  ({ image: '', mobileImage: '', alt: '', title: '', text: '', ctaText: '', link: null });

/** The section library, in the order the editor offers it. */
export const SECTION_LIBRARY: SectionType[] = [
  { type: 'HERO', keys: ['ctaText', 'link'], title: true, subtitle: true, image: true, defaults: () => ({}) },
  {
    type: 'BANNER_CAROUSEL', keys: ['slides', 'autoplay'], title: true, subtitle: false, image: false,
    defaults: () => ({ slides: [emptySlide()], autoplay: true }),
  },
  { type: 'BANNER', keys: ['ctaText', 'link'], title: true, subtitle: true, image: true, defaults: () => ({}) },
  {
    type: 'QUICK_ACTIONS', keys: ['actions'], title: true, subtitle: false, image: false,
    defaults: () => ({ actions: ['WHATSAPP', 'CALL', 'CATEGORIES'] }),
  },
  {
    type: 'CATEGORIES', keys: ['categoryIds', 'limit'], title: true, subtitle: true, image: false,
    defaults: () => ({ categoryIds: [], limit: 8 }),
  },
  {
    type: 'HEALTH_CONCERNS', keys: ['categoryIds'], title: true, subtitle: true, image: false,
    defaults: () => ({ categoryIds: [] }),
  },
  {
    type: 'PRODUCT_ROW', keys: ['source', 'categoryId', 'brandId', 'groupCode', 'limit'],
    title: true, subtitle: true, image: false, defaults: () => ({ source: 'BEST_SELLERS', limit: 10 }),
  },
  {
    type: 'BRANDS', keys: ['brandIds', 'limit'], title: true, subtitle: true, image: false,
    defaults: () => ({ brandIds: [], limit: 12 }),
  },
  { type: 'BUY_AGAIN', keys: ['limit'], title: false, subtitle: false, image: false, defaults: () => ({ limit: 8 }) },
  {
    type: 'RECENTLY_VIEWED', keys: ['limit'], title: false, subtitle: false, image: false,
    defaults: () => ({ limit: 5 }),
  },
  { type: 'OFFER', keys: [], title: true, subtitle: true, image: false, defaults: () => ({}) },
  // the store's live offer codes (storefront plan R3); offered only while the offers switch is on
  { type: 'OFFERS', keys: ['limit'], title: true, subtitle: false, image: false, defaults: () => ({ limit: 6 }) },
  { type: 'REVIEWS', keys: ['limit'], title: true, subtitle: false, image: false, defaults: () => ({ limit: 5 }) },
  // published articles from Lylac-One's health library (storefront plan R5);
  // offered only while the articles switch is on
  {
    type: 'ARTICLES', keys: ['articleIds', 'limit'], title: true, subtitle: false, image: false,
    defaults: () => ({ articleIds: [], limit: 3 }),
  },
  {
    type: 'FEATURES', keys: ['features'], title: false, subtitle: false, image: false,
    defaults: () => ({ features: [] }),
  },
  {
    type: 'FAQ', keys: ['items'], title: true, subtitle: true, image: false,
    defaults: () => ({ items: [{ question: '', answer: '' }] }),
  },
  {
    type: 'STORE_INFO', keys: ['show'], title: false, subtitle: false, image: false,
    defaults: () => ({ show: [...STORE_INFO_PARTS] }),
  },
  { type: 'CATALOGUE', keys: [], title: false, subtitle: false, image: false, defaults: () => ({}) },
  {
    type: 'SEARCH_TERMS', keys: ['terms'], title: false, subtitle: false, image: false,
    defaults: () => ({ terms: [''] }),
  },
];

const BY_TYPE = new Map(SECTION_LIBRARY.map(entry => [entry.type, entry]));

export const sectionType = (type: string): SectionType | undefined => BY_TYPE.get(type);

let nextUid = 1;

const parse = (configuration?: string | null): Record<string, any> => {
  try {
    const value = JSON.parse(configuration || '{}');
    return value && typeof value === 'object' && !Array.isArray(value) ? value : {};
  } catch {
    return {};
  }
};

/** True once the store saved from this editor: a section carries settings version 1. */
export const isArranged = (saved: HomepageSection[] | null | undefined): boolean =>
  (saved || []).some(section => Number(parse(section.configuration).v) >= 1);

/** A new section of a type from the library, switched on, for everyone, with no dates. */
export const newSection = (type: string): EditorSection => {
  const entry = sectionType(type);
  return {
    uid: nextUid++, sectionType: type, title: '', subtitle: '', imageUrl: '', active: true,
    startsAt: '', endsAt: '', audience: 'ALL', settings: entry ? entry.defaults() : {}, known: !!entry,
  };
};

/** Today's features list, where a feature may be a plain string. */
const featureList = (features: unknown): Record<string, string>[] => (Array.isArray(features) ? features : [])
    .map(feature => typeof feature === 'string'
      ? { title: feature, desc: '', icon: 'Sparkles' }
      : { title: feature?.title || '', desc: feature?.desc || '', icon: feature?.icon || 'Sparkles' })
    .filter(feature => feature.title);

/** A saved section as an editable one; settings a type does not take are dropped (the server refuses them). */
export const toEditorSection = (section: HomepageSection): EditorSection => {
  const entry = sectionType(section.sectionType);
  const stored = parse(section.configuration);
  const base = {
    uid: nextUid++,
    sectionType: section.sectionType,
    title: section.title || '',
    subtitle: section.subtitle || '',
    imageUrl: section.imageUrl || '',
    active: section.active !== false,
    startsAt: typeof stored.startsAt === 'string' ? stored.startsAt : '',
    endsAt: typeof stored.endsAt === 'string' ? stored.endsAt : '',
    audience: (['ALL', 'GUEST', 'SIGNED_IN'].includes(stored.audience) ? stored.audience : 'ALL') as Audience,
  };
  if (!entry) {
    return { ...base, settings: stored, known: false, original: section };
  }
  const settings: Record<string, any> = { ...entry.defaults() };
  entry.keys.filter(key => key in stored).forEach(key => settings[key] = stored[key]);
  if (section.sectionType === 'FEATURES') {
    settings.features = featureList(stored.features);
  }
  return { ...base, settings, known: true };
};

/**
 * Today's page as editable sections, in today's order, so nothing disappears when a store starts
 * arranging (§7.6): its hero, offers and banners as saved, then categories, featured products,
 * the catalogue, buy again, its features and its information.
 */
export const defaultSections = (saved: HomepageSection[] | null | undefined): EditorSection[] => {
  const list = saved || [];
  const ofType = (...types: string[]) =>
    list.filter(section => types.includes((section.sectionType || '').toUpperCase()));
  const hero = ofType('HERO')[0];
  const features = ofType('FEATURES')[0];
  return [
    hero ? toEditorSection({ ...hero, sectionType: 'HERO' }) : newSection('HERO'),
    ...ofType('OFFER').map(section => toEditorSection(section)),
    ...ofType('BANNER', 'IMAGE').map(section => toEditorSection({ ...section, sectionType: 'BANNER' })),
    newSection('CATEGORIES'),
    { ...newSection('PRODUCT_ROW'), settings: { source: 'FEATURED', limit: 10 } },
    newSection('CATALOGUE'),
    newSection('BUY_AGAIN'),
    features ? toEditorSection(features) : newSection('FEATURES'),
    newSection('STORE_INFO'),
  ];
};

/** The sections to edit: the saved list when arranged, else the default layout. */
export const editorSections = (saved: HomepageSection[] | null | undefined): EditorSection[] =>
  isArranged(saved) ? (saved || []).map(section => toEditorSection(section)) : defaultSections(saved);

const blank = (value: unknown) => value === null || value === undefined || value === ''
  || (Array.isArray(value) && value.length === 0);

/** Drops empty keys from a slide, an FAQ item or a link, as the server stores them. */
const cleaned = (value: Record<string, any>): Record<string, any> => {
  const out: Record<string, any> = {};
  Object.keys(value).forEach(key => {
    const item = typeof value[key] === 'string' ? value[key].trim() : value[key];
    if (!blank(item)) {
      out[key] = item;
    }
  });
  return out;
};

/** A typed link as saved, or null when no type is chosen. */
export const cleanLink = (link: any): Record<string, any> | null => {
  if (!link || !link.type) {
    return null;
  }
  if (['PRODUCT', 'CATEGORY', 'BRAND'].includes(link.type)) {
    const id = Number(link.id);
    return Number.isInteger(id) && id > 0 ? { type: link.type, id } : { type: link.type };
  }
  if (link.type === 'SEARCH') {
    return { type: 'SEARCH', term: String(link.term || '').trim() };
  }
  return { type: link.type };
};

/** An editable section as the API takes it, at its place in the list. */
export const toHomepageSection = (section: EditorSection, index: number): HomepageSection => {
  if (!section.known && section.original) {
    return { ...section.original, displayOrder: index + 1 };
  }
  const entry = sectionType(section.sectionType);
  const settings: Record<string, any> = { v: 1 };
  if (section.startsAt) {
    settings.startsAt = section.startsAt;
  }
  if (section.endsAt) {
    settings.endsAt = section.endsAt;
  }
  if (section.audience && section.audience !== 'ALL') {
    settings.audience = section.audience;
  }
  (entry ? entry.keys : Object.keys(section.settings)).forEach(key => {
    let value = section.settings[key];
    if (key === 'link') {
      value = cleanLink(value);
    } else if (key === 'slides' && Array.isArray(value)) {
      value = value.map(slide => {
        const out = cleaned({ ...slide, link: null });
        const link = cleanLink(slide.link);
        return link ? { ...out, link } : out;
      });
    } else if (key === 'terms' && Array.isArray(value)) {
      value = value.map(term => String(term ?? '').trim()).filter(term => term);
    } else if ((key === 'items' || key === 'features') && Array.isArray(value)) {
      value = value.map(cleaned).filter(item => Object.keys(item).length);
    } else if (typeof value === 'string') {
      value = value.trim();
    }
    if (!blank(value)) {
      settings[key] = value;
    }
  });
  if (section.sectionType === 'PRODUCT_ROW') {
    // only the key the chosen source uses is kept
    const source = settings.source;
    if (source !== 'CATEGORY') {
 delete settings.categoryId;
};
    if (source !== 'BRAND') {
 delete settings.brandId;
}
    if (source !== 'GROUP') {
 delete settings.groupCode;
}
  }
  return {
    sectionType: section.sectionType,
    title: (entry?.title !== false && section.title.trim()) || null,
    subtitle: (entry?.subtitle !== false && section.subtitle.trim()) || null,
    imageUrl: (entry?.image !== false && section.imageUrl.trim()) || null,
    configuration: JSON.stringify(settings),
    displayOrder: index + 1,
    active: section.active,
  };
};

export interface StoreLists {
  categoryIds: number[];
  brandIds: number[];
  groupCodes: string[];
}

/**
 * Problems the editor marks before saving (§7.6 "needs attention"): a chosen category, brand or
 * group that no longer exists, a missing required choice, a slide with no picture or title, or a
 * wide banner picture without a phone picture. Keys are i18n keys under STOREFRONT.ATTENTION.
 */
export const needsAttention = (section: EditorSection, lists: StoreLists): string[] => {
  if (!section.known) {
    return [];
  }
  const problems: string[] = [];
  const s = section.settings;
  const missing = (ids: unknown, known: number[]) =>
    (Array.isArray(ids) ? ids : []).some(id => !known.includes(Number(id)));
  if (section.startsAt && section.endsAt && section.endsAt <= section.startsAt) {
    problems.push('DATES');
  }
  switch (section.sectionType) {
    case 'CATEGORIES':
      if (missing(s.categoryIds, lists.categoryIds)) {
 problems.push('MISSING_CATEGORY');
};
      break;
    case 'ARTICLES':
      if (!Array.isArray(s.articleIds) || !s.articleIds.length) {
        problems.push('CHOOSE_ARTICLES');
      }
      break;
    case 'HEALTH_CONCERNS':
      if (!Array.isArray(s.categoryIds) || !s.categoryIds.length) {
 problems.push('CHOOSE_CATEGORIES');
}
      if (missing(s.categoryIds, lists.categoryIds)) {
 problems.push('MISSING_CATEGORY');
}
      break;
    case 'BRANDS':
      if (missing(s.brandIds, lists.brandIds)) {
 problems.push('MISSING_BRAND');
}
      break;
    case 'PRODUCT_ROW':
      if (s.source === 'CATEGORY' && !lists.categoryIds.includes(Number(s.categoryId))) {
 problems.push('MISSING_CATEGORY');
}
      if (s.source === 'BRAND' && !lists.brandIds.includes(Number(s.brandId))) {
 problems.push('MISSING_BRAND');
}
      if (s.source === 'GROUP' && !lists.groupCodes.includes(s.groupCode)) {
 problems.push('MISSING_GROUP');
}
      break;
    case 'SEARCH_TERMS': {
      const terms = (Array.isArray(s.terms) ? s.terms : []).map(term => String(term ?? '').trim()).filter(term => term);
      if (!terms.length) {
        problems.push('NO_TERMS');
      }
      break;
    }
    case 'BANNER_CAROUSEL': {
      const slides = Array.isArray(s.slides) ? s.slides : [];
      if (!slides.length) {
 problems.push('NO_SLIDES');
}
      if (slides.some(slide => !slide.image && !(slide.title || '').trim())) {
 problems.push('SLIDE_EMPTY');
}
      if (slides.some(slide => slide.image && !(slide.title || '').trim() && !(slide.alt || '').trim())) {
        problems.push('SLIDE_ALT');
      }
      if (slides.some(slide => slide.image && !slide.mobileImage)) {
 problems.push('PHONE_PICTURE');
}
      break;
    }
    case 'QUICK_ACTIONS':
      if (!Array.isArray(s.actions) || !s.actions.length) {
 problems.push('CHOOSE_ACTIONS');
}
      break;
    case 'FAQ': {
      const items = Array.isArray(s.items) ? s.items : [];
      if (!items.length || items.some(item => !(item.question || '').trim() || !(item.answer || '').trim())) {
        problems.push('FAQ_INCOMPLETE');
      }
      break;
    }
    case 'OFFER':
      if (!section.title.trim()) {
 problems.push('OFFER_TITLE');
}
      break;
    default:
      break;
  }
  return problems;
};

/** How many product rows are switched on; the server allows eight. */
export const activeProductRows = (sections: EditorSection[]): number =>
  sections.filter(section => section.sectionType === 'PRODUCT_ROW' && section.active).length;
