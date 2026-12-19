import { MENU_ITEMS } from './pages-menu';

describe('catalogue menu visibility', () => {
  const catalogue: any = MENU_ITEMS.find(item => item.key === 'COMPONENTS.CATALOUGE_MANAGEMENT');
  const products: any = catalogue.children.find((item: any) => item.key === 'COMPONENTS.PRODUCTS');
  const visible = (item: any) => item.guards.some((guard: () => boolean) => guard());

  let previous: string | null;
  beforeEach(() => previous = localStorage.getItem('roles'));
  afterEach(() => previous === null ? localStorage.removeItem('roles') : localStorage.setItem('roles', previous));

  it('shows the catalogue and product list to a catalogue admin', () => {
    localStorage.setItem('roles', JSON.stringify({ isAdminCatalogue: true }));

    expect(visible(catalogue)).toBeTrue();
    products.children.forEach((item: any) => expect(visible(item)).toBeTrue());
  });

  it('keeps the catalogue hidden from an order admin', () => {
    localStorage.setItem('roles', JSON.stringify({ isAdminOrder: true }));

    expect(visible(catalogue)).toBeFalse();
  });
});
