import { classRate, gstSplit } from './gst-split';

describe('gstSplit', () => {
  it('splits an MRP that includes GST into taxable value and tax', () => {
    expect(gstSplit(105, 5)).toEqual({ taxable: 100, gst: 5 });
    expect(gstSplit(112, 12)).toEqual({ taxable: 100, gst: 12 });
    expect(gstSplit(24.4, 12)).toEqual({ taxable: 21.79, gst: 2.61 });
  });

  it('carries no tax at a nil rate, and nothing when a value is missing', () => {
    expect(gstSplit(105, 0)).toEqual({ taxable: 105, gst: 0 });
    expect(gstSplit(null, 5)).toBeNull();
    expect(gstSplit(105, null)).toBeNull();
  });

  it('reads the rate in force today', () => {
    expect(classRate({ id: 1, code: 'MED', name: 'Medicine', current: { rate: 5, category: 'TAXABLE' } })).toBe(5);
    expect(classRate({ id: 1, code: 'MED', name: 'Medicine', current: null })).toBeNull();
    expect(classRate(null)).toBeNull();
  });
});
