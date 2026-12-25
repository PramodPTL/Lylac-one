import { NbMenuItem } from '@nebular/theme';

export declare abstract class MenuItem extends NbMenuItem {
  key?: string;
  children?: MenuItem[];
  parent?: MenuItem;
  guards?: any[];
  /** Shown only while this storefront feature is switched on (ADR 0044). */
  storefrontFeature?: 'offers' | 'reviews' | 'articles' | 'analytics';
}
