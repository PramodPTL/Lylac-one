// Pure helpers for the storefront activity page (storefront plan R6, §16.3).

export interface ActivitySection { section: string; seen: number; clicks: number }

export interface SavedSection { id?: number | null; sectionType?: string; title?: string | null }

/**
 * A readable name for a counted section: "Banner carousel: Monsoon offers, slide 2". A key the
 * store no longer has keeps its key, so a removed section is still shown.
 */
export const sectionLabel = (key: string, saved: SavedSection[], typeName: (type: string) => string): string => {
  const [id, slide] = String(key).split(':');
  const match = (saved || []).find(section => section.id != null && String(section.id) === id);
  if (!match) {
    return key;
  }
  const name = [typeName(match.sectionType || ''), match.title].filter(Boolean).join(': ');
  return slide !== undefined && /^\d+$/.test(slide) ? `${name}, slide ${Number(slide) + 1}` : name;
};

/** Clicks for every hundred times a section was seen, or null when it was never seen. */
export const clickRate = (section: ActivitySection): number | null =>
  section.seen > 0 ? Math.round((section.clicks / section.seen) * 1000) / 10 : null;

/** Sections with a banner click first, then by how often they were seen. */
export const sortSections = (sections: ActivitySection[]): ActivitySection[] =>
  [...(sections || [])].sort((a, b) => (b.clicks - a.clicks) || (b.seen - a.seen));
