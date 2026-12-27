import { Subject, of } from 'rxjs';

import { ErpPurchasingComponent } from './erp-purchasing.component';

describe('ErpPurchasingComponent', () => {
  let units: { [path: string]: Subject<any> };
  let post: jasmine.Spy;
  let screen: ErpPurchasingComponent;
  const strip = { unitCode: 'STRIP', factor: 10 };
  const box = { unitCode: 'BOX', factor: 100 };

  beforeEach(() => {
    units = {};
    post = jasmine.createSpy('post').and.returnValue(new Subject());
    const products = [{ productId: 1, baseUnit: 'TABLET' }, { productId: 2, baseUnit: 'BOTTLE' }];
    const get = (path: string) => path.endsWith('/units') ? units[path] = new Subject()
      : of(path === '/catalog/products' ? products : []);
    const getPage = () => of({ items: [], total: 0 });
    screen = new ErpPurchasingComponent({ can: () => true, get, getQuietly: get, getPage, post } as any,
      { error: () => { } } as any,
      { instant: (k: string) => k } as any);
    screen.ngOnInit();
  });

  const reply = (id: number) => units[`/catalog/products/${id}/units`];

  it('buys by the strip unless another unit is chosen', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    reply(1).next([box, strip]);
    expect(line.unit).toBe('STRIP');
    expect(line.units.map(u => u.code)).toEqual(['TABLET', 'BOX', 'STRIP']);
    screen.saveDraft();
    const sent = JSON.parse(JSON.stringify(post.calls.mostRecent().args[1].lines[0]));
    expect(sent.unit).toBe('STRIP');
    expect('units' in sent || 'unitsFailed' in sent).toBeFalse();
  });

  it('buys a product without packs in its own unit', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 2);
    reply(2).next([]);
    expect(line.unit).toBe('BOTTLE');
    expect(screen.unitsKnown).toBeTrue();
  });

  it('cannot be saved when the packs cannot be read, until another try reads them', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    reply(1).error({ status: 500 });
    expect(line.unit).toBeNull();
    expect(line.unitsFailed).toBeTrue();
    expect(screen.unitsKnown).toBeFalse();

    screen.chooseProduct(line, 1);
    expect(line.unitsFailed).toBeFalse();
    expect(screen.unitsKnown).toBeFalse();
    reply(1).next([strip]);
    expect(line.unit).toBe('STRIP');
    expect(screen.unitsKnown).toBeTrue();
  });

  it('shows no failure of an earlier product', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    screen.chooseProduct(line, 2);
    reply(1).error({ status: 500 });
    expect(line.unitsFailed).toBeFalse();
    reply(2).next([]);
    expect(screen.unitsKnown).toBeTrue();
  });

  it('keeps the failure on screen when an earlier product fails after it', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    screen.chooseProduct(line, 2);
    reply(2).error({ status: 500 });
    reply(1).error({ status: 500 });
    expect(line.unitsFailed).toBeTrue();
  });

  it('waits for the unit before the bill can be saved, and ignores that of an earlier product', () => {
    const line = screen.entry.lines[0];
    expect(screen.unitsKnown).toBeTrue();
    screen.chooseProduct(line, 1);
    screen.chooseProduct(line, 2);
    reply(1).next([strip]);
    expect(screen.unitsKnown).toBeFalse();
    reply(2).next([]);
    expect(line.unit).toBe('BOTTLE');
    expect(screen.unitsKnown).toBeTrue();
  });
});
