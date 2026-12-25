import { CdkDragDrop, moveItemInArray } from '@angular/cdk/drag-drop';
import { Component, OnInit } from '@angular/core';
import { UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { environment } from '../../../../environments/environment';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { CrudService } from '../../shared/services/crud.service';
import { StoreService } from '../services/store.service';
import {
  COLOR_FIELDS, CORNERS, FONTS, incompleteDays, StorefrontSettings,
  ThemeSettings, toBusinessHours, toDayRows, toTheme,
} from './storefront-settings';
import {
  activeProductRows, defaultSections, editorSections, EditorSection, emptySlide, FAQ_MAX, GUARDED_SOURCES,
  TERM_LENGTH, TERMS_MAX,
  isArranged, LINK_TYPES, needsAttention, newSection, PRODUCT_ROWS_MAX, QUICK_ACTIONS, ROW_SOURCES,
  SECTION_LIBRARY, sectionType, SLIDES_MAX, STORE_INFO_PARTS, StoreLists, SWITCHED_SECTIONS, toHomepageSection,
} from './storefront-sections';

const HEX_COLOR = /^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;
const MAX_SECTIONS = 30;

interface Named { id: number; name: string }

/**
 * A store's theme, opening hours and home page sections, as its shoppers see them. The sections
 * are arranged in the home page editor (storefront plan R1, §7 and §13).
 */
@Component({
  selector: 'ngx-store-storefront',
  templateUrl: './store-storefront.component.html',
  styleUrls: ['./store-storefront.component.scss'],
  standalone: false,
})
export class StoreStorefrontComponent implements OnInit {
  readonly colorFields = COLOR_FIELDS;
  readonly fonts = FONTS;
  readonly corners = CORNERS;
  readonly maxSections = MAX_SECTIONS;
  /** Section types to add; the offers row only while the offers switch is on (R3). */
  library = SECTION_LIBRARY.map(entry => entry.type).filter(type => !SWITCHED_SECTIONS.has(type));
  readonly quickActions = QUICK_ACTIONS;
  readonly rowSources = ROW_SOURCES;
  readonly guardedSources = GUARDED_SOURCES;
  readonly storeInfoParts = STORE_INFO_PARTS;
  readonly linkTypes = LINK_TYPES;
  readonly productRowsMax = PRODUCT_ROWS_MAX;
  readonly slidesMax = SLIDES_MAX;
  readonly faqMax = FAQ_MAX;
  readonly termsMax = TERMS_MAX;
  readonly termLength = TERM_LENGTH;
  readonly sidemenuLinks = [
    { id: '0', key: 'COMPONENTS.STORE_BRANDING', link: 'store-branding' },
    { id: '1', key: 'COMPONENTS.STORE_LANDING', link: 'store-landing' },
    { id: '2', key: 'COMPONENTS.STORE_DETAILS', link: 'store' },
    { id: '3', key: 'COMPONENTS.STORE_DELIVERY', link: 'store-delivery' },
    { id: '4', key: 'COMPONENTS.STORE_STOCK', link: 'store-stock' },
  ];
  selectedItem = '1';

  code: string;
  loading = false;
  saving = false;
  loadFailed = false;
  form: UntypedFormGroup;
  /** The home page sections being edited, in order. */
  editor: EditorSection[] = [];
  /** The section whose form is open. */
  open: number | null = null;
  /** True when the store had saved from this editor before; else the editor shows the default layout. */
  arranged = false;
  sectionsChanged = false;
  saved = false;
  newType = 'BANNER_CAROUSEL';
  categories: Named[] = [];
  brands: Named[] = [];
  /** Published library articles for the ARTICLES section; loaded only while the articles switch is on. */
  articles: Named[] = [];
  groups: string[] = [];
  listsLoaded = false;
  /** Products with no pharmacy details yet, which promoted rows leave out (§9.1). */
  unclassified: number | null = null;
  slug = '';
  private loadedTheme: ThemeSettings | null = null;
  private savedSections: any[] = [];

  constructor(
    private storeService: StoreService,
    private crud: CrudService,
    private fb: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private router: Router,
    private activatedRoute: ActivatedRoute,
    private storefrontFeatures: StorefrontFeaturesService,
  ) {
    this.fill({});
  }

  get theme(): UntypedFormGroup {
    return this.form.get('theme') as UntypedFormGroup;
  }

  get days(): UntypedFormArray {
    return this.form.get('days') as UntypedFormArray;
  }

  get lists(): StoreLists {
    return {
      categoryIds: this.categories.map(c => c.id),
      brandIds: this.brands.map(b => b.id),
      groupCodes: this.groups,
    };
  }

  get productRowsOn(): number {
    return activeProductRows(this.editor);
  }

  get previewUrl(): string {
    const base = (environment as any).storefrontUrl || '';
    return base && this.slug ? `${base.replace(/\/$/, '')}/${this.slug}` : '';
  }

  ngOnInit() {
    this.code = this.activatedRoute.snapshot.paramMap.get('code');
    this.load();
    this.loadLists();
    // a section type behind a switch shows in the library only while its feature is on (ADR 0044)
    this.storefrontFeatures.features().subscribe(features => {
      this.library = SECTION_LIBRARY.map(entry => entry.type)
        .filter(type => !SWITCHED_SECTIONS.has(type) || features[SWITCHED_SECTIONS.get(type)]);
      if (features.articles) {
        this.crud.get('/v1/articles', { count: 12 }).subscribe({
          next: list => this.articles = (list?.articles || [])
            .filter((article: any) => typeof article?.id === 'number')
            .map((article: any) => ({ id: article.id, name: article.title })),
          error: () => this.articles = [],
        });
      }
    });
  }

  load() {
    this.loading = true;
    this.loadFailed = false;
    this.storeService.getStorefrontSettings(this.code).subscribe({
      next: settings => {
        this.fill(settings || {});
        this.loading = false;
      },
      error: () => {
        this.loadFailed = true;
        this.loading = false;
      },
    });
  }

  route(link: string) {
    this.router.navigate(['pages/store-management/' + link + '/', this.code]);
  }

  /** The colour picker needs a full colour; an empty or short value shows white. */
  swatch(field: string): string {
    const value = this.theme.get(field).value;
    return /^#[0-9a-fA-F]{6}$/.test(value) ? value : '#ffffff';
  }

  pickColor(field: string, event: Event) {
    this.theme.get(field).setValue((event.target as HTMLInputElement).value);
    this.form.markAsDirty();
  }

  // ---- the home page editor ----

  trackSection(_: number, section: EditorSection) {
    return section.uid;
  }

  typeOf(section: EditorSection) {
    return sectionType(section.sectionType);
  }

  attention(section: EditorSection): string[] {
    return this.listsLoaded ? needsAttention(section, this.lists) : [];
  }

  changed() {
    this.sectionsChanged = true;
    this.saved = false;
  }

  toggleOpen(index: number) {
    this.open = this.open === index ? null : index;
  }

  addSection() {
    if (this.editor.length >= MAX_SECTIONS) {
      return;
    }
    this.editor.push(newSection(this.newType));
    this.open = this.editor.length - 1;
    this.changed();
  }

  removeSection(index: number) {
    this.editor.splice(index, 1);
    this.open = null;
    this.changed();
  }

  /** Moves a section by one place: the keyboard way to reorder. */
  moveSection(index: number, step: number) {
    const target = index + step;
    if (target < 0 || target >= this.editor.length) {
      return;
    }
    moveItemInArray(this.editor, index, target);
    this.open = this.open === index ? target : this.open;
    this.changed();
  }

  drop(event: CdkDragDrop<EditorSection[]>) {
    if (event.previousIndex === event.currentIndex) {
      return;
    }
    moveItemInArray(this.editor, event.previousIndex, event.currentIndex);
    this.open = null;
    this.changed();
  }

  /** Back to today's page in today's order, built from the saved sections (§13 "reset to default"). */
  resetToDefault() {
    if (!window.confirm(this.translate.instant('STOREFRONT.RESET_CONFIRM'))) {
      return;
    }
    this.editor = defaultSections(this.savedSections);
    this.open = null;
    this.changed();
  }

  /** Adds or removes a value of a checkbox list (actions, store information parts). */
  toggleValue(section: EditorSection, key: string, value: string | number) {
    const list: any[] = Array.isArray(section.settings[key]) ? [...section.settings[key]] : [];
    const at = list.indexOf(value);
    if (at >= 0) {
      list.splice(at, 1);
    } else {
      list.push(value);
    }
    section.settings[key] = list;
    this.changed();
  }

  hasValue(section: EditorSection, key: string, value: string | number): boolean {
    return Array.isArray(section.settings[key]) && section.settings[key].includes(value);
  }

  /** Ids picked in a multiple select, as numbers. */
  pickIds(section: EditorSection, key: string, event: Event) {
    const select = event.target as HTMLSelectElement;
    section.settings[key] = Array.from(select.selectedOptions).map(option => Number(option.value));
    this.changed();
  }

  addItem(section: EditorSection, key: string, max: number) {
    const list = Array.isArray(section.settings[key]) ? section.settings[key] : (section.settings[key] = []);
    if (list.length >= max) {
      return;
    }
    list.push(key === 'slides' ? emptySlide() : key === 'items' ? { question: '', answer: '' }
      : key === 'terms' ? '' : { title: '', desc: '', icon: 'Sparkles' });
    this.changed();
  }

  /** Keeps a text box in place while its text, a plain string, changes. */
  trackByIndex(index: number): number {
    return index;
  }

  removeItem(section: EditorSection, key: string, index: number) {
    section.settings[key].splice(index, 1);
    this.changed();
  }

  moveItem(section: EditorSection, key: string, index: number, step: number) {
    const list = section.settings[key];
    if (index + step < 0 || index + step >= list.length) {
      return;
    }
    moveItemInArray(list, index, index + step);
    this.changed();
  }

  /** The link object of a section or slide, made when first edited. */
  linkOf(holder: Record<string, any>): Record<string, any> {
    if (!holder.link || typeof holder.link !== 'object') {
      holder.link = { type: '' };
    }
    return holder.link;
  }

  save() {
    this.form.markAllAsTouched();
    if (this.productRowsOn > PRODUCT_ROWS_MAX) {
      this.toastr.error(this.translate.instant('STOREFRONT.TOO_MANY_ROWS', { max: PRODUCT_ROWS_MAX }));
      return;
    }
    if (this.form.invalid || incompleteDays(this.days.value).length) {
      this.toastr.error(this.translate.instant('STOREFRONT.FIX_ERRORS'));
      return;
    }
    const body: StorefrontSettings = {
      themeConfig: toTheme(this.loadedTheme, this.theme.value),
      businessHours: toBusinessHours(this.days.value),
      homepageSections: this.editor.map(toHomepageSection),
    };
    this.saving = true;
    this.storeService.updateStorefrontSettings(this.code, body).subscribe({
      next: saved => {
        this.fill(saved || {});
        this.saving = false;
        this.saved = true;
        this.toastr.success(this.translate.instant('STOREFRONT.SAVED'));
      },
      error: error => {
        this.saving = false;
        this.toastr.error(error?.error?.message || this.translate.instant('STOREFRONT.SAVE_FAILED'));
      },
    });
  }

  incomplete(): number[] {
    return incompleteDays(this.days.value);
  }

  private fill(settings: StorefrontSettings) {
    this.loadedTheme = settings.themeConfig || null;
    const theme = this.loadedTheme || {};
    this.form = this.fb.group({
      theme: this.fb.group({
        ...COLOR_FIELDS.reduce((fields, name) =>
          ({ ...fields, [name]: [theme[name] || '', Validators.pattern(HEX_COLOR)] }), {}),
        fontFamily: [theme.fontFamily || ''],
        borderRadius: [theme.borderRadius || ''],
      }),
      days: this.fb.array(toDayRows(settings.businessHours).map(day => this.fb.group(day))),
    });
    this.savedSections = settings.homepageSections || [];
    this.arranged = isArranged(this.savedSections);
    this.editor = editorSections(this.savedSections);
    this.sectionsChanged = false;
    this.open = null;
  }

  /** The store's categories, brands and product groups for the pickers and "needs attention" marks. */
  private loadLists() {
    const byStore = { store: this.code };
    let pending = 3;
    const done = () => this.listsLoaded = --pending === 0;
    this.crud.get('/v1/category', { ...byStore, filter: 'visible', count: 200 }).subscribe({
      next: list => {
        const flat: Named[] = [];
        const walk = (items: any[], depth: number) => (items || []).forEach(item => {
          if (typeof item?.id === 'number') {
            flat.push({ id: item.id, name: '\u00a0\u00a0'.repeat(depth) + (item.description?.name || item.code) });
          }
          walk(item?.children, depth + 1);
        });
        walk(list?.categories, 0);
        this.categories = flat;
        done();
      },
      error: done,
    });
    this.crud.get('/v1/manufacturers', { ...byStore, count: 200 }).subscribe({
      next: list => {
        this.brands = (list?.manufacturers || [])
          .filter((brand: any) => typeof brand?.id === 'number' && brand.code !== 'DEFAULT')
          .map((brand: any) => ({ id: brand.id, name: brand.description?.name || brand.code }));
        done();
      },
      error: done,
    });
    this.crud.get('/v1/private/product/groups', byStore).subscribe({
      next: groups => {
        this.groups = (Array.isArray(groups) ? groups : []).map((group: any) => group?.code).filter(Boolean);
        done();
      },
      error: done,
    });
    this.crud.get('/v1/private/storefront/classification', byStore).subscribe({
      next: answer => this.unclassified = typeof answer?.unclassified === 'number' ? answer.unclassified : null,
      error: () => this.unclassified = null,
    });
    this.storeService.getStore(this.code).subscribe({
      next: details => this.slug = details?.profile?.slug || '',
      error: () => this.slug = '',
    });
  }
}
