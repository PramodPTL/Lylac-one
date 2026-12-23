import { asList } from './as-list';

describe('asList', () => {
  it('keeps a list as it is', () => {
    const list = [1, 2];
    expect(asList(list)).toBe(list);
  });

  it('reads every other value as an empty list', () => {
    [null, undefined, {}, 'text', 3, { data: [1] }].forEach(value => expect(asList(value)).toEqual([]));
  });
});
