import { Component, EventEmitter, Input, OnDestroy, OnInit, Output } from '@angular/core';
import {
  AbstractControl, UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators,
} from '@angular/forms';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { concat, forkJoin, Observable, of, Subscription } from 'rxjs';
import { finalize, toArray } from 'rxjs/operators';

import { ImageBrowserComponent } from '../../../../@theme/components/image-browser/image-browser.component';
import { buildQuillModules, quillHtmlValueGetter } from '../../../shared/editor/quill-config';
import { ConfigService } from '../../../shared/services/config.service';
import { StorageService } from '../../../shared/services/storage.service';
import { asList } from '../../../shared/utils/as-list';
import { slugify } from '../../../shared/utils/slugifying';
import { validators } from '../../../shared/validation/validators';
import { below, categoryNodes, CategoryNode, flat } from '../categories-list/category-node';
import { CategoryService } from '../services/category.service';

const TEXTS = ['name', 'friendlyUrl', 'title', 'highlights', 'metaDescription', 'description'];

/** Adds or edits a category in the drawer of the category tree. */
@Component({
  selector: 'ngx-category-form',
  templateUrl: './category-form.component.html',
  styleUrls: ['./category-form.component.scss'],
  standalone: false,
})
export class CategoryFormComponent implements OnInit, OnDestroy {
  @Input() categoryId: number | null;
  /** Only when it is not the signed-in store (platform admin). */
  @Input() store: string;
  @Output() saved = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  form: UntypedFormGroup;
  category: any;
  languages: string[] = [];
  language: string;
  parents: { value: string; label: string }[] = [];
  loading = false;
  failed = false;
  saving = false;
  /** Something is stored, so the tree has to be read again. */
  stored = false;
  /** The fields that rarely change. */
  more = false;

  readonly quillModules = buildQuillModules(insert => this.customButton(insert));
  readonly htmlValueGetter = quillHtmlValueGetter;

  private tree: CategoryNode[] = [];
  private subs = new Subscription();

  constructor(
    private fb: UntypedFormBuilder,
    private categoryService: CategoryService,
    private configService: ConfigService,
    private storage: StorageService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private dialogs: NbDialogService,
  ) { }

  get dirty(): boolean {
    return !!this.form?.dirty;
  }

  get descriptions(): UntypedFormArray {
    return this.form.get('descriptions') as UntypedFormArray;
  }

  get pictureUrl(): string {
    const store = this.store ? `?store=${encodeURIComponent(this.store)}` : '';
    return this.categoryId ? `/v1/private/category/${this.categoryId}/image${store}` : '';
  }

  ngOnInit() {
    this.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  load() {
    const store = this.store || this.storage.getMerchant();
    this.loading = true;
    this.failed = false;
    this.subs.add(forkJoin([
      this.categoryId ? this.categoryService.getCategoryById(this.categoryId, this.store) : of(null),
      this.categoryService.getListOfCategories({ store, lang: this.storage.getLanguage(), count: 200, page: 0 }),
      this.configService.getListOfSupportedLanguages(store),
    ]).pipe(finalize(() => this.loading = false)).subscribe({
      next: ([category, list, languages]) => {
        this.category = category;
        this.tree = categoryNodes(list?.categories);
        this.languages = asList<any>(languages).map(l => l.code);
        const mine = this.storage.getLanguage();
        this.language = this.languages.includes(mine) ? mine : this.languages[0];
        this.listParents();
        this.build();
      },
      error: () => this.failed = true,
    }));
  }

  wrong(control: AbstractControl): boolean {
    return control.invalid && (control.dirty || control.touched);
  }

  /** The address follows the name, and so does the code of a new category until it is typed. */
  changeName(index: number) {
    const texts = this.descriptions.at(index);
    const slug = slugify(texts.value.name);
    texts.patchValue({ friendlyUrl: slug });
    const code = this.form.controls.code;
    if (!this.categoryId && code.pristine && index === 0) {
      code.setValue(slug);
    }
  }

  save() {
    this.form.markAllAsTouched();
    if (this.saving) {
      return;
    }
    if (this.form.invalid) {
      this.showFirstError();
      return;
    }
    this.saving = true;
    const save$: Observable<any> = this.categoryId ? this.change() : this.categoryService.addCategory(this.body(), this.store);
    this.subs.add(save$.pipe(finalize(() => this.saving = false)).subscribe({
      next: () => {
        this.stored = true;
        this.toastr.success(this.translate.instant('CATEGORIES.SAVED', { name: this.form.value.descriptions[0]?.name }));
        this.saved.emit();
      },
      error: err => {
        // the category may be stored and only a subcategory not
        this.stored = !!this.categoryId;
        if (err?.status === 409) {
          this.form.controls.code.setErrors({ taken: true });
          this.more = true;
        } else {
          this.toastr.error(this.translate.instant('CATEGORIES.NOT_SAVED'));
        }
      },
    }));
  }

  /** After a move, the categories below are saved as well: only then the API knows their new place. */
  private change(): Observable<any> {
    const { code, featured, ...change } = this.body();
    const moved = this.form.value.parent !== this.parentOf(this.category);
    const node = flat(this.tree).find(row => row.node.id === this.categoryId)?.node;
    return concat(
      this.categoryService.changeCategory(this.categoryId, change, this.store),
      ...(moved && node ? below(node).map(child => this.categoryService.changeCategory(child.id, {}, this.store)) : []),
    ).pipe(toArray());
  }

  private showFirstError() {
    const { code } = this.form.controls;
    const texts = this.descriptions.controls.find(d => d.invalid);
    if (texts && !this.descriptions.controls.some(d => d.invalid && d.value.language === this.language)) {
      this.language = texts.value.language;
    }
    const nameOnly = this.descriptions.controls.every(d => d.get('friendlyUrl').valid || d.get('name').invalid);
    this.more = this.more || (code.invalid && !texts) || !nameOnly;
  }

  private parentOf(category: any): string {
    return category?.parent?.id ? `${category.parent.id}` : '';
  }

  /** A category cannot be put inside itself or below itself. */
  private listParents() {
    const rows = flat(this.tree);
    const self = rows.find(row => row.node.id === this.categoryId)?.node;
    const not = new Set(self ? [self, ...below(self)].map(n => n.id) : []);
    this.parents = rows.filter(row => !not.has(row.node.id))
      .map(({ node, depth }) => ({ value: `${node.id}`, label: `${'– '.repeat(depth)}${node.name}` }));
  }

  private build() {
    const notBlank = (control: AbstractControl): ValidationErrors | null =>
      `${control.value ?? ''}`.trim() ? null : { required: true };
    const stored = (language: string) => asList<any>(this.category?.descriptions).find(d => d.language === language);
    this.form = this.fb.group({
      code: [this.category?.code || '', [Validators.required, Validators.pattern(validators.alphanumericwithhyphen)]],
      parent: [this.parentOf(this.category)],
      visible: [this.category ? !!this.category.visible : true],
      descriptions: this.fb.array(this.languages.map(language => this.fb.group({
        language: [language],
        ...Object.fromEntries(TEXTS.map(key => [
          key, [stored(language)?.[key] ?? '', key === 'name' || key === 'friendlyUrl' ? [notBlank] : []],
        ])),
      }))),
    });
  }

  /** A text left empty in one language is taken from the first language that has it. */
  private body(): any {
    const { code, parent, visible, descriptions } = this.form.value;
    const first = (key: string) => descriptions.map(d => d[key]).find(text => !!text) || '';
    const rows = flat(this.tree).map(row => row.node);
    const inside = rows.find(node => `${node.id}` === parent);
    const siblings = (inside ? inside.children : this.tree).filter(node => node.id !== this.categoryId);
    const last = Math.max(0, ...siblings.map(node => node.sortOrder)) + 1;
    return {
      code,
      visible,
      featured: false,
      parent: inside ? { id: inside.id, code: inside.code } : null,
      // new here: at the end
      sortOrder: this.categoryId && parent === this.parentOf(this.category) ? this.category.sortOrder : last,
      descriptions: descriptions.map(d => ({
        ...d, ...Object.fromEntries(TEXTS.map(key => [key, d[key] || first(key)])), name: d.name.trim(),
      })),
    };
  }

  private customButton(insert: (url: string) => void) {
    this.dialogs.open(ImageBrowserComponent, {}).onClose.subscribe(name => name && insert(name));
  }
}
