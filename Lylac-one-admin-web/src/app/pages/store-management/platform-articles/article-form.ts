// Pure helpers for the article library screens (storefront plan R5, §9.4 and §13).

export type BlockType = 'HEADING' | 'PARAGRAPH' | 'LIST' | 'IMAGE' | 'CALLOUT';
export const BLOCK_TYPES: BlockType[] = ['HEADING', 'PARAGRAPH', 'LIST', 'IMAGE', 'CALLOUT'];
export const MAX_BLOCKS = 100;
const SLUG = /^[a-z0-9]+(-[a-z0-9]+)*$/;

export interface ArticleBlock {
  type: BlockType;
  text?: string;
  level?: number;
  /** One item per line in the editor. */
  items?: string[];
  ordered?: boolean;
  src?: string;
  alt?: string;
}

export interface ArticleDraft {
  slug: string;
  title: string;
  summary: string;
  category: string;
  cover?: string | null;
  author: string;
  metaTitle?: string | null;
  metaDescription?: string | null;
  blocks: ArticleBlock[];
}

export const emptyBlock = (type: BlockType): ArticleBlock => {
  switch (type) {
    case 'LIST':
      return { type, items: [''], ordered: false };
    case 'IMAGE':
      return { type, src: '', alt: '' };
    case 'HEADING':
      return { type, text: '', level: 2 };
    default:
      return { type, text: '' };
  }
};

/** A slug from a title: lower case, digits and single hyphens. */
export const slugFrom = (title: string): string =>
  (title || '').toLowerCase().normalize('NFKD').replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 120);

/** The first problem with a draft, as a translation key, or null. The server checks again. */
export const articleProblem = (draft: ArticleDraft): string | null => {
  if (!SLUG.test(draft.slug || '')) {
    return 'ARTICLES.SLUG_INVALID';
  }
  if (!draft.title?.trim() || !draft.summary?.trim() || !draft.category?.trim() || !draft.author?.trim()) {
    return 'ARTICLES.FIELDS_REQUIRED';
  }
  if (!draft.blocks?.length) {
    return 'ARTICLES.NO_BLOCKS';
  }
  if (draft.blocks.length > MAX_BLOCKS) {
    return 'ARTICLES.TOO_MANY_BLOCKS';
  }
  for (const block of draft.blocks) {
    if (block.type === 'LIST' && !(block.items || []).some(item => item.trim())) {
      return 'ARTICLES.EMPTY_BLOCK';
    }
    if (block.type === 'IMAGE' && (!(block.src || '').startsWith('/static/') || !block.alt?.trim())) {
      return 'ARTICLES.IMAGE_INVALID';
    }
    if (block.type !== 'LIST' && block.type !== 'IMAGE' && !block.text?.trim()) {
      return 'ARTICLES.EMPTY_BLOCK';
    }
  }
  return null;
};

/** The body the API takes: empty list lines left out, text trimmed. */
export const toArticleBody = (draft: ArticleDraft): ArticleDraft => ({
  ...draft,
  slug: draft.slug.trim(),
  title: draft.title.trim(),
  summary: draft.summary.trim(),
  category: draft.category.trim(),
  author: draft.author.trim(),
  cover: draft.cover?.trim() || null,
  metaTitle: draft.metaTitle?.trim() || null,
  metaDescription: draft.metaDescription?.trim() || null,
  blocks: draft.blocks.map(block => block.type === 'LIST'
    ? { ...block, items: (block.items || []).map(item => item.trim()).filter(Boolean) }
    : { ...block, text: block.text?.trim(), alt: block.alt?.trim(), src: block.src?.trim() }),
});

/** Moves a block up (-1) or down (+1); out of range leaves the list as it is. */
export const moveBlock = (blocks: ArticleBlock[], index: number, step: number): ArticleBlock[] => {
  const target = index + step;
  if (target < 0 || target >= blocks.length) {
    return blocks;
  }
  const copy = [...blocks];
  [copy[index], copy[target]] = [copy[target], copy[index]];
  return copy;
};
