import { asList } from './as-list';

export interface CategoryRow {
  id: number;
  code: string;
  name: string;
  depth: number;
  category: any;
}

/** The category tree of GET /v1/category as one list, children right after their parent. */
export const categoryRows = (tree: any, depth = 0): CategoryRow[] =>
  asList<any>(tree).reduce((rows, category) => [
    ...rows,
    { id: category.id, code: category.code, name: category.description?.name || category.code, depth, category },
    ...categoryRows(category.children, depth + 1),
  ], []);

/** The same for a select, where the level shows as dashes. */
export const categoryOptions = (tree: any): { value: string; label: string }[] =>
  categoryRows(tree).map(row => ({ value: `${row.id}`, label: `${'– '.repeat(row.depth)}${row.name}` }));
