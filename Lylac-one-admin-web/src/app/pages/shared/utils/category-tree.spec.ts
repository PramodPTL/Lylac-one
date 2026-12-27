import { categoryOptions, categoryRows } from './category-tree';

describe('category tree', () => {
  const tree = [
    { id: 1, code: 'fever', description: { name: 'Fever' }, children: [{ id: 4, code: 'syrups', description: null }] },
    { id: 2, code: 'baby', description: { name: 'Baby care' }, children: [] },
  ];

  it('lists children right after their parent', () => {
    expect(categoryRows(tree).map(row => [row.id, row.name, row.depth]))
      .toEqual([[1, 'Fever', 0], [4, 'syrups', 1], [2, 'Baby care', 0]]);
    expect(categoryOptions(tree)[1]).toEqual({ value: '4', label: '– syrups' });
  });

  it('is empty for an answer that is no list', () => {
    expect(categoryRows({ message: 'x' })).toEqual([]);
  });
});
