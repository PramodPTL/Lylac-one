/** Request and response of /api/v1/private/store/{code}/storefront, and how the form maps to it. */

export interface ThemeSettings {
  [other: string]: unknown;
  primaryColor?: string | null;
  secondaryColor?: string | null;
  accentColor?: string | null;
  backgroundColor?: string | null;
  textColor?: string | null;
  fontFamily?: string | null;
  borderRadius?: string | null;
  headerStyle?: string | null;
}

export interface BusinessDay {
  dayOfWeek: number;
  openingTime?: string | null;
  closingTime?: string | null;
  closed?: boolean;
  twentyFourHours?: boolean;
}

export interface HomepageSection {
  sectionType: string;
  title?: string | null;
  subtitle?: string | null;
  imageUrl?: string | null;
  configuration?: string | null;
  displayOrder?: number;
  active?: boolean;
}

export interface StorePolicy {
  policyType: string;
  title: string;
  content: string;
  active?: boolean;
}

export interface SocialLink {
  platform: string;
  url: string;
  displayOrder?: number;
  active?: boolean;
}

export interface StorefrontSettings {
  themeConfig?: ThemeSettings | null;
  businessHours?: BusinessDay[] | null;
  homepageSections?: HomepageSection[] | null;
  /** Left out of a save, the stored ones stay. */
  policies?: StorePolicy[] | null;
  /** Left out of a save, the stored ones stay. */
  socialLinks?: SocialLink[] | null;
}

/** The policies the page offers; a store has at most one of each. */
export const POLICY_TYPES = ['RETURN', 'DELIVERY', 'PRIVACY', 'TERMS'];

/** The platforms the storefront's footer has an icon for (its `SOCIAL_ICONS`), in the order shown there. */
export const SOCIAL_PLATFORMS = ['FACEBOOK', 'INSTAGRAM', 'TWITTER', 'YOUTUBE'];

export const COLOR_FIELDS = ['primaryColor', 'secondaryColor', 'accentColor', 'backgroundColor', 'textColor'];

/** System fonts only: the storefront's security policy loads no fonts from other sites. */
export const FONTS = [
  { label: 'Inter / system sans', value: 'Inter, sans-serif' },
  { label: 'System', value: 'system-ui, sans-serif' },
  { label: 'Arial', value: 'Arial, sans-serif' },
  { label: 'Verdana', value: 'Verdana, sans-serif' },
  { label: 'Georgia (serif)', value: 'Georgia, serif' },
  { label: 'Times (serif)', value: '"Times New Roman", serif' },
];

/** The header styles the storefront's stylesheet knows (`data-header-style` in its globals.css). */
export const HEADER_STYLES = ['minimal', 'classic'];

export const CORNERS = ['0px', '4px', '8px', '12px', '16px', '24px'];

/** The section types the storefront draws. */
export const SECTION_TYPES = ['HERO', 'BANNER', 'FEATURES', 'OFFER'];

/** 1 is Monday, 7 is Sunday. */
export const DAYS = [1, 2, 3, 4, 5, 6, 7];

export type DayStatus = 'unset' | 'open' | 'closed' | 'allDay';

export interface DayRow {
  dayOfWeek: number;
  status: DayStatus;
  openingTime: string;
  closingTime: string;
}

export interface SectionRow {
  sectionType: string;
  title: string;
  subtitle: string;
  imageUrl: string;
  buttonText: string;
  features: string;
  active: boolean;
  /** The stored settings, so keys this screen does not edit are kept. */
  configuration: string;
}

const time = (value?: string | null) => (value || '').slice(0, 5);

export const toDayRows = (hours: BusinessDay[] | null | undefined): DayRow[] => DAYS.map(dayOfWeek => {
    const saved = (hours || []).find(day => day.dayOfWeek === dayOfWeek);
    let status: DayStatus = 'unset';
    if (saved) {
      status = saved.closed ? 'closed' : saved.twentyFourHours ? 'allDay' : 'open';
    }
    return { dayOfWeek, status, openingTime: time(saved?.openingTime), closingTime: time(saved?.closingTime) };
  });

export const toBusinessHours = (rows: DayRow[]): BusinessDay[] => rows
  .filter(row => row.status !== 'unset')
  .map(row => ({
    dayOfWeek: row.dayOfWeek,
    closed: row.status === 'closed',
    twentyFourHours: row.status === 'allDay',
    openingTime: row.status === 'open' && row.openingTime ? `${time(row.openingTime)}:00` : null,
    closingTime: row.status === 'open' && row.closingTime ? `${time(row.closingTime)}:00` : null,
  }));

/** The days marked open that still need two different times. */
export const incompleteDays = (rows: DayRow[]): number[] => rows
    .filter(row => row.status === 'open'
      && (!row.openingTime || !row.closingTime || row.openingTime === row.closingTime))
    .map(row => row.dayOfWeek);

const parse = (configuration?: string | null): Record<string, any> => {
  try {
    const value = JSON.parse(configuration || '{}');
    return value && typeof value === 'object' && !Array.isArray(value) ? value : {};
  } catch {
    return {};
  }
};

/** One feature a line: "Title | description". */
const featureLines = (features: unknown): string => (Array.isArray(features) ? features : [])
    .map(f => typeof f === 'string' ? f : [f?.title, f?.desc].filter(Boolean).join(' | '))
    .join('\n');

export const toSectionRow = (section: HomepageSection): SectionRow => {
  const settings = parse(section.configuration);
  return {
    sectionType: section.sectionType,
    title: section.title || '',
    subtitle: section.subtitle || '',
    imageUrl: section.imageUrl || '',
    buttonText: settings.ctaText || '',
    features: featureLines(settings.features),
    active: section.active !== false,
    configuration: section.configuration || '',
  };
};

export const toSection = (row: SectionRow, index: number): HomepageSection => {
  const settings = parse(row.configuration);
  const set = (key: string, value: unknown) => {
    if (value) {
      settings[key] = value;
    } else {
      delete settings[key];
    }
  };
  set('ctaText', row.buttonText.trim());
  if (row.sectionType === 'FEATURES') {
    const icons = new Map((Array.isArray(settings.features) ? settings.features : [])
      .map((f: any) => [f?.title, f?.icon]));
    const features = row.features.split('\n').map(line => line.trim()).filter(Boolean).map(line => {
      const [title, ...rest] = line.split('|');
      const name = title.trim();
      return { title: name, desc: rest.join('|').trim(), icon: icons.get(name) || 'Sparkles' };
    });
    set('features', features.length ? features : null);
  }
  return {
    sectionType: row.sectionType,
    title: row.title.trim() || null,
    subtitle: row.subtitle.trim() || null,
    imageUrl: row.imageUrl.trim() || null,
    configuration: Object.keys(settings).length ? JSON.stringify(settings) : null,
    displayOrder: index + 1,
    active: row.active,
  };
};

/** The theme to send: what was loaded, with the screen's values over it; none when nothing is set. */
export const toTheme = (loaded: ThemeSettings | null | undefined, edited: ThemeSettings): ThemeSettings | null => {
  const values: ThemeSettings = {};
  Object.keys(edited).forEach(key => values[key] = String(edited[key] || '').trim() || null);
  const nothingSet = Object.values(values).every(value => value === null);
  return !loaded && nothingSet ? null : { ...(loaded || {}), ...values };
};

const linkOf = (links: SocialLink[] | null | undefined, platform: string) =>
  (links || []).find(link => (link.platform || '').toUpperCase() === platform);

/** One address a platform; empty when the store has none. */
export const toSocialFields = (links: SocialLink[] | null | undefined): Record<string, string> =>
  SOCIAL_PLATFORMS.reduce((fields, platform) => ({ ...fields, [platform]: linkOf(links, platform)?.url || '' }), {});

/** The links to send: the filled fields first, then stored links to platforms the page does not edit. */
export const toSocialLinks = (
  loaded: SocialLink[] | null | undefined, fields: Record<string, string>,
): SocialLink[] => [
  ...SOCIAL_PLATFORMS.filter(platform => (fields[platform] || '').trim()).map(platform => {
    const url = fields[platform].trim();
    const saved = linkOf(loaded, platform);
    // a link hidden earlier stays hidden until its address changes
    return { platform, url, active: saved?.url === url ? saved.active !== false : true };
  }),
  ...(loaded || []).filter(link => !SOCIAL_PLATFORMS.includes((link.platform || '').toUpperCase())),
].map((link, index) => ({ ...link, displayOrder: index + 1 }));

/** The policies to send, from the form's rows. */
export const toPolicies = (rows: StorePolicy[]): StorePolicy[] => rows.map(row => ({
  policyType: row.policyType, title: row.title.trim(), content: row.content.trim(), active: !!row.active,
}));
