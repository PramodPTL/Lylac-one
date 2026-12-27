import { SavedFiltersComponent } from './saved-filters.component';

describe('SavedFiltersComponent', () => {
  const key = 'ly-filters:test';
  const show = (current: Record<string, string>) => {
    const part = new SavedFiltersComponent();
    part.storageKey = key;
    part.current = current;
    part.ngOnChanges();
    return part;
  };

  beforeEach(() => localStorage.removeItem(key));
  afterEach(() => localStorage.removeItem(key));

  it('offers to save only filters that are in use and not saved yet', () => {
    expect(show({ q: '', category: '' }).canSave).toBeFalse();
    const part = show({ q: '', category: '4' });
    expect(part.canSave).toBeTrue();
    part.save(' Fever ');
    expect(part.canSave).toBeFalse();
    expect(show({}).saved).toEqual([{ name: 'Fever', values: { category: '4' } }]);
  });

  it('replaces a filter of the same name and removes one', () => {
    show({ category: '4' }).save('Mine');
    const part = show({ brand: '2' });
    part.save('Mine');
    expect(part.saved.length).toBe(1);
    part.remove(part.saved[0]);
    expect(show({}).saved).toEqual([]);
  });

  it('starts empty when what is stored cannot be read', () => {
    localStorage.setItem(key, '{broken');
    expect(show({}).saved).toEqual([]);
  });
});
