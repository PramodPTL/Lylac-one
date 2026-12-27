import { Component, Input } from '@angular/core';

import { imageSrc } from '../../../shared/utils/storefront-images';
import { EditorSection } from '../storefront-sections';
import { ThemeSettings } from '../storefront-settings';
import { PreviewTheme, previewTheme } from './preview-theme';

/** The texts and pictures of the store as they stand in the form. */
export interface PreviewStore {
  name: string;
  shortDescription: string;
  description: string;
  cover: string;
  logo: string;
  phone: string;
}

/** Drawn as a row of tiles; everything else without its own drawing shows its heading. */
const TILES: Record<string, string> = {
  /* eslint-disable @typescript-eslint/naming-convention -- the API's section types */
  CATEGORIES: 'tiles',
  HEALTH_CONCERNS: 'tiles',
  BRANDS: 'tiles',
  PRODUCT_ROW: 'products',
  CATALOGUE: 'products',
  BUY_AGAIN: 'products',
  RECENTLY_VIEWED: 'products',
  HERO: 'hero',
  BANNER: 'banner',
  BANNER_CAROUSEL: 'banner',
  /* eslint-enable @typescript-eslint/naming-convention */
};

/**
 * A sketch of the store's home page from what is in the form now, before saving. It is not the real
 * storefront: that one refuses to be framed, and could only show what is saved.
 */
@Component({
  selector: 'ngx-storefront-preview',
  templateUrl: './storefront-preview.component.html',
  styleUrls: ['./storefront-preview.component.scss'],
  standalone: false,
})
export class StorefrontPreviewComponent {
  @Input() store: PreviewStore;
  @Input() settings: ThemeSettings;
  @Input() sections: EditorSection[] = [];

  device: 'desktop' | 'phone' = 'desktop';
  /** On a narrow screen the preview is folded away until asked for. */
  unfolded = false;

  readonly slots = [1, 2, 3, 4];

  get theme(): PreviewTheme {
    return previewTheme(this.settings);
  }

  /** What shoppers would find on the page; suggested searches live in the search box. */
  get shown(): EditorSection[] {
    return this.sections.filter(section => section.active && section.sectionType !== 'SEARCH_TERMS');
  }

  get slogan(): string {
    return this.hero?.title?.trim() || this.store.shortDescription;
  }

  get tagline(): string {
    return this.hero?.subtitle?.trim() || this.store.description;
  }

  get heroImage(): string {
    return imageSrc(this.hero?.imageUrl || this.store.cover) || this.store.logo;
  }

  private get hero(): EditorSection | undefined {
    return this.shown.find(section => section.sectionType === 'HERO');
  }

  track(_: number, section: EditorSection) {
    return section.uid;
  }

  kind(section: EditorSection): string {
    return TILES[section.sectionType] || 'other';
  }

  /** The picture and words of a banner; for rotating banners, of the first slide. */
  banner(section: EditorSection): { image: string; title: string; text: string } {
    const slide = section.settings.slides?.[0];
    return slide ? { image: imageSrc(slide.image), title: slide.title, text: slide.text }
      : { image: imageSrc(section.imageUrl), title: section.title, text: section.subtitle };
  }
}
