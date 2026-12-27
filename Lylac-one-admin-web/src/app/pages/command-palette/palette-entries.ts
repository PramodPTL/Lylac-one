import { MenuItem } from '../menu-item';

export interface PaletteEntry {
  title: string;
  /** The groups the entry sits in, for entries with the same name ("ERP", "Advanced / Shipping"). */
  path?: string;
  link: string;
  params?: Record<string, string>;
}

/** Every page the side menu shows this user, in menu order. Hidden entries stay hidden here. */
export const menuEntries = (menu: MenuItem[], path = ''): PaletteEntry[] => (menu || [])
  .filter(item => !item.hidden)
  .reduce<PaletteEntry[]>((all, item) => all.concat(item.children
    ? menuEntries(item.children, path ? `${path} / ${item.title}` : item.title)
    : [{ title: item.title, path, link: item.link }]), []);

const plain = (text: string) => text.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');

/** Entries that contain every word typed, in any order; those that start with the text come first. */
export const matching = (entries: PaletteEntry[], text: string): PaletteEntry[] => {
  const typed = plain(text.trim());
  const words = typed.split(/\s+/);
  const starts = (entry: PaletteEntry) => plain(entry.title).startsWith(typed);
  const found = entries.filter(entry => {
    const all = plain(`${entry.title} ${entry.path || ''}`);
    return words.every(word => all.includes(word));
  });
  return [...found.filter(starts), ...found.filter(entry => !starts(entry))];
};

/** Ways to look the text up in the lists this user may open: the list does the search. */
export const searches = (
  entries: PaletteEntry[], text: string, say: (key: string, params: Record<string, string>) => string,
): PaletteEntry[] => {
  const typed = text.trim();
  const may = (link: string) => entries.some(entry => entry.link === link);
  if (!typed) {
    return [];
  }
  const number = /^#?(\d+)$/.exec(typed)?.[1];
  return [
    ...(may('/pages/orders') && number
      ? [{ title: say('PALETTE.OPEN_ORDER', { number }), link: `/pages/orders/order-details/${number}` }] : []),
    ...(may('/pages/orders')
      ? [{ title: say('PALETTE.FIND_ORDERS', { text: typed }), link: '/pages/orders', params: { q: typed } }] : []),
    ...(may('/pages/catalogue/products') ? [{
      title: say('PALETTE.FIND_PRODUCTS', { text: typed }), link: '/pages/catalogue/products', params: { q: typed },
    }] : []),
  ];
};
