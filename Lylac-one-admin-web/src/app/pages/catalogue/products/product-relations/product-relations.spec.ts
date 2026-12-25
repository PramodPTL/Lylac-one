import { addable, asLinkedProduct, productRows, RELATIONS_MAX } from './product-relations';

describe('product relations (storefront plan §8.8)', () => {
  it('reads a product row with its name, else its SKU', () => {
    expect(asLinkedProduct({ id: 4, sku: 'A', description: { name: 'Balm' } }))
      .toEqual({ id: 4, sku: 'A', name: 'Balm', published: true });
    expect(asLinkedProduct({ id: 5, sku: 'B', visible: false })?.name).toBe('B');
    expect(asLinkedProduct({ id: 5, sku: 'B', visible: false })?.published).toBe(false);
    expect(asLinkedProduct({ sku: 'no id' })).toBeNull();
  });

  it('offers neither the product itself nor one already linked', () => {
    const rows = [{ id: 1, sku: 'SELF' }, { id: 2, sku: 'LINKED' }, { id: 3, sku: 'NEW' }];
    const linked = [{ id: 2, sku: 'LINKED', name: 'Linked', published: true }];
    expect(addable(rows, 1, linked).map(row => row.id)).toEqual([3]);
  });

  it('reads a page or a bare list', () => {
    expect(productRows({ products: [{ id: 1 }] }).length).toBe(1);
    expect(productRows([{ id: 1 }, { id: 2 }]).length).toBe(2);
    expect(productRows(null)).toEqual([]);
    expect(RELATIONS_MAX).toBe(10);
  });
});
