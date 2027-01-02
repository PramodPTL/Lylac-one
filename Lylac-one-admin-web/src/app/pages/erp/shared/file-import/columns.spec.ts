import { guessColumns, inOurColumns, isMatched, matchFor, rememberColumns } from './columns';

describe('matching the columns of a file', () => {
  const fields = [{ key: 'sku', required: true }, { key: 'name', required: true }, { key: 'price' }, { key: 'gst' }];

  beforeEach(() => localStorage.removeItem('lylac.import-columns'));
  afterAll(() => localStorage.removeItem('lylac.import-columns'));

  it('knows the usual names, in any order and however they are written', () => {
    expect(guessColumns(['MedicineName', 'GST Rate %', 'Code', 'M.R.P.', 'Shelf'], fields))
      .toEqual({ sku: 2, name: 0, price: 3, gst: 1 });
  });

  it('prefers the own name of a field, and uses a column once', () => {
    expect(guessColumns(['MRP', 'Price', 'Product', 'Name'], fields)).toEqual({ sku: -1, name: 3, price: 1, gst: -1 });
    const twice = guessColumns(['rate'], [{ key: 'price' }, { key: 'selling_price' }]);
    expect(Object.values(twice)).toEqual([0, -1]);
  });

  it('writes the matched columns under our names and leaves the others out', () => {
    const match = { sku: 2, name: 0, price: -1, gst: 1 };
    expect(isMatched(fields, match)).toBeTrue();
    expect(isMatched(fields, { ...match, name: -1 })).toBeFalse();
    expect(inOurColumns([['Dolo', '5', 'D1', 'A3'], ['Short']], fields, match))
      .toEqual([['sku', 'name', 'gst'], ['D1', 'Dolo', '5'], ['', 'Short', '']]);
  });

  it('remembers the choice for the next file with the same columns, per kind of file', () => {
    const header = ['A', 'Name'];
    rememberColumns('PRODUCTS', header, { sku: 0, name: 1, price: -1, gst: -1 });
    expect(matchFor('PRODUCTS', header, fields).sku).toBe(0);
    expect(matchFor('CUSTOMERS', header, fields).sku).toBe(-1);
    expect(matchFor('PRODUCTS', ['A', 'Name', 'B'], fields).sku).toBe(-1);
  });

  it('falls back to the guess when what it remembered makes no sense', () => {
    localStorage.setItem('lylac.import-columns', '{"PRODUCTS:name":{"name":9}}');
    expect(matchFor('PRODUCTS', ['Name'], fields).name).toBe(0);
    localStorage.setItem('lylac.import-columns', 'not json');
    expect(matchFor('PRODUCTS', ['Name'], fields).name).toBe(0);
  });
});
