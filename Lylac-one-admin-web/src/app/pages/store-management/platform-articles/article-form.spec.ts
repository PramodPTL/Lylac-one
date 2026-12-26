import { articleProblem, emptyBlock, moveBlock, slugFrom, toArticleBody } from './article-form';

describe('article library helpers', () => {
  const draft = () => ({
    slug: 'storing-medicines', title: 'Storing medicines', summary: 'Where to keep them.',
    category: 'Using medicines safely', author: 'Editorial team',
    blocks: [{ type: 'PARAGRAPH' as const, text: 'Keep cool.' }],
  });

  it('makes an address from a title', () => {
    expect(slugFrom('  Fever in Adults: When to get help! ')).toBe('fever-in-adults-when-to-get-help');
  });

  it('names the first problem with a draft', () => {
    expect(articleProblem(draft())).toBeNull();
    expect(articleProblem({ ...draft(), slug: 'Bad Slug' })).toBe('ARTICLES.SLUG_INVALID');
    expect(articleProblem({ ...draft(), title: ' ' })).toBe('ARTICLES.FIELDS_REQUIRED');
    expect(articleProblem({ ...draft(), blocks: [] })).toBe('ARTICLES.NO_BLOCKS');
    expect(articleProblem({ ...draft(), blocks: [emptyBlock('LIST')] })).toBe('ARTICLES.EMPTY_BLOCK');
    expect(articleProblem({ ...draft(), blocks: [{ type: 'IMAGE', src: 'https://x.test/a.png', alt: 'a' }] }))
      .toBe('ARTICLES.IMAGE_INVALID');
    const many = Array.from({ length: 101 }, () => ({ type: 'PARAGRAPH' as const, text: 'p' }));
    expect(articleProblem({ ...draft(), blocks: many })).toBe('ARTICLES.TOO_MANY_BLOCKS');
  });

  it('cleans the body and moves blocks', () => {
    const body = toArticleBody({ ...draft(), cover: ' ', blocks: [{ type: 'LIST', items: [' One ', '', 'Two'] }] });
    expect(body.cover).toBeNull();
    expect(body.blocks[0].items).toEqual(['One', 'Two']);
    const blocks = [emptyBlock('HEADING'), emptyBlock('PARAGRAPH')];
    expect(moveBlock(blocks, 0, 1).map(b => b.type)).toEqual(['PARAGRAPH', 'HEADING']);
    expect(moveBlock(blocks, 0, -1)).toBe(blocks);
  });
});
