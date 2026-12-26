import { asList } from '../../../shared/utils/as-list';

export interface CategoryNode {
  id: number;
  code: string;
  name: string;
  visible: boolean;
  sortOrder: number;
  parentId: number | null;
  children: CategoryNode[];
}

/** The tree of GET /v1/category in the order a store sees it; the API sorts only the top level. */
export const categoryNodes = (tree: any, parentId: number | null = null): CategoryNode[] =>
  asList<any>(tree).map(c => ({
    id: c.id,
    code: c.code,
    name: c.description?.name || c.code,
    visible: !!c.visible,
    sortOrder: c.sortOrder ?? 0,
    parentId,
    children: categoryNodes(c.children, c.id),
  })).sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id);

/** The categories below this one, parents before their children. */
export const below = (node: CategoryNode): CategoryNode[] =>
  node.children.reduce((all, child) => [...all, child, ...below(child)], []);

/** Every category of the tree with its level. */
export const flat = (nodes: CategoryNode[], depth = 0): { node: CategoryNode; depth: number }[] =>
  nodes.reduce((all, node) => [...all, { node, depth }, ...flat(node.children, depth + 1)], []);
