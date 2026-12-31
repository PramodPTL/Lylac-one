import { CdkDragDrop, moveItemInArray } from '@angular/cdk/drag-drop';
import { Component, EventEmitter, Input, OnChanges, OnDestroy, OnInit, Output, SimpleChanges } from '@angular/core';
import { Subscription } from 'rxjs';

import { CrudService } from '../../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../../shared/services/storefront-features.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog/confirm.service';
import { heldRoles } from '../../../shared/utils/held-roles';
import { HomepageSection } from '../storefront-settings';
import {
  activeProductRows, defaultSections, EditorSection, emptySlide, FAQ_MAX, GUARDED_SOURCES, LINK_TYPES,
  needsAttention, newSection, PRODUCT_ROWS_MAX, QUICK_ACTIONS, ROW_SOURCES, SECTION_LIBRARY, sectionType,
  SLIDES_MAX, STORE_INFO_PARTS, StoreLists, SWITCHED_SECTIONS, TERM_LENGTH, TERMS_MAX,
} from '../storefront-sections';

const MAX_SECTIONS = 30;

interface Named { id: number; name: string }

/**
 * The home page editor (storefront plan R1, §7 and §13): the sections in order, a form for each type
 * and the section library. It changes the given list in place and says so; the page saves it.
 */
@Component({
  selector: 'ngx-sections-editor',
  templateUrl: './sections-editor.component.html',
  styleUrls: ['./sections-editor.component.scss'],
  standalone: false,
})
export class SectionsEditorComponent implements OnChanges, OnInit, OnDestroy {
  @Input() code: string;
  /** The sections being edited, in order. */
  @Input() sections: EditorSection[] = [];
  /** The sections as saved: "today's page" is built from them. */
  @Input() saved: HomepageSection[] = [];
  /** False while the store never saved an arrangement of its own. */
  @Input() arranged = false;
  @Output() edited = new EventEmitter<void>();

  /** Who the catalogue route lets in (pages-routing.module.ts); store admins see no link to it. */
  readonly opensProducts = ['isSuperadmin', 'isAdmin', 'isAdminRetail', 'isAdminCatalogue']
    .some(role => heldRoles()[role]);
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
  /** The section whose form is open. */
  open: number | null = null;
  newType = 'BANNER_CAROUSEL';
  categories: Named[] = [];
  brands: Named[] = [];
  /** Published library articles for the ARTICLES section; loaded only while the articles switch is on. */
  articles: Named[] = [];
  groups: string[] = [];
  listsLoaded = false;
  /** Products with no pharmacy details yet, which promoted rows leave out (§9.1). */
  unclassified: number | null = null;
  private subs = new Subscription();

  constructor(
    private crud: CrudService,
    private storefrontFeatures: StorefrontFeaturesService,
    private confirm: ConfirmService,
  ) { }

  get lists(): StoreLists {
    return {
      categoryIds: this.categories.map(c => c.id),
      brandIds: this.brands.map(b => b.id),
      groupCodes: this.groups,
    };
  }

  get productRowsOn(): number {
    return activeProductRows(this.sections);
  }

  ngOnInit() {
    this.loadLists();
    // a section type behind a switch shows in the library only while its feature is on (ADR 0044)
    this.subs.add(this.storefrontFeatures.features().subscribe(features => {
      this.library = SECTION_LIBRARY.map(entry => entry.type)
        .filter(type => !SWITCHED_SECTIONS.has(type) || features[SWITCHED_SECTIONS.get(type)]);
      if (features.articles) {
        this.subs.add(this.crud.get('/v1/articles', { count: 12 }).subscribe({
          next: list => this.articles = (list?.articles || [])
            .filter((article: any) => typeof article?.id === 'number')
            .map((article: any) => ({ id: article.id, name: article.title })),
          error: () => this.articles = [],
        }));
      }
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes.sections) {
      this.open = null;
    }
  }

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
    this.edited.emit();
  }

  toggleOpen(index: number) {
    this.open = this.open === index ? null : index;
  }

  addSection() {
    if (this.sections.length >= MAX_SECTIONS) {
      return;
    }
    this.sections.push(newSection(this.newType));
    this.open = this.sections.length - 1;
    this.changed();
  }

  removeSection(index: number) {
    this.sections.splice(index, 1);
    this.open = null;
    this.changed();
  }

  /** Moves a section by one place: the keyboard way to reorder. */
  moveSection(index: number, step: number) {
    const target = index + step;
    if (target < 0 || target >= this.sections.length) {
      return;
    }
    moveItemInArray(this.sections, index, target);
    this.open = this.open === index ? target : this.open;
    this.changed();
  }

  drop(event: CdkDragDrop<EditorSection[]>) {
    if (event.previousIndex === event.currentIndex) {
      return;
    }
    moveItemInArray(this.sections, event.previousIndex, event.currentIndex);
    this.open = null;
    this.changed();
  }

  /** Back to today's page in today's order, built from the saved sections (§13 "reset to default"). */
  resetToDefault() {
    this.subs.add(this.confirm.ask({
      heading: 'STOREFRONT.RESET', text: 'STOREFRONT.RESET_CONFIRM', confirm: 'STOREFRONT.RESET',
    }).subscribe(sure => {
      if (sure) {
        this.sections.splice(0, this.sections.length, ...defaultSections(this.saved));
        this.open = null;
        this.changed();
      }
    }));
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

  /** The store's categories, brands and product groups for the pickers and "needs attention" marks. */
  private loadLists() {
    const byStore = { store: this.code };
    let pending = 3;
    const done = () => this.listsLoaded = --pending === 0;
    this.subs.add(this.crud.get('/v1/category', { ...byStore, filter: 'visible', count: 200 }).subscribe({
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
    }));
    this.subs.add(this.crud.get('/v1/manufacturers', { ...byStore, count: 200 }).subscribe({
      next: list => {
        this.brands = (list?.manufacturers || [])
          .filter((brand: any) => typeof brand?.id === 'number' && brand.code !== 'DEFAULT')
          .map((brand: any) => ({ id: brand.id, name: brand.description?.name || brand.code }));
        done();
      },
      error: done,
    }));
    this.subs.add(this.crud.get('/v1/private/product/groups', byStore).subscribe({
      next: groups => {
        this.groups = (Array.isArray(groups) ? groups : []).map((group: any) => group?.code).filter(Boolean);
        done();
      },
      error: done,
    }));
    this.subs.add(this.crud.get('/v1/private/storefront/classification', byStore).subscribe({
      next: answer => this.unclassified = typeof answer?.unclassified === 'number' ? answer.unclassified : null,
      error: () => this.unclassified = null,
    }));
  }
}
