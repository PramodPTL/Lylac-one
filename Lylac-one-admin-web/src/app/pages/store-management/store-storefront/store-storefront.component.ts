import { Component, HostListener, OnInit } from '@angular/core';
import { UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { concat, forkJoin, Observable, of } from 'rxjs';
import { catchError, map, toArray } from 'rxjs/operators';

import { CurrentStoreService } from '../../shared/services/current-store.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { checkFile, imageSrc } from '../../shared/utils/storefront-images';
import { StoreService } from '../services/store.service';
import { PreviewStore } from './storefront-preview/storefront-preview.component';
import {
  COLOR_FIELDS, CORNERS, FONTS, HEADER_STYLES, incompleteDays, POLICY_TYPES, SOCIAL_PLATFORMS, SocialLink,
  StorefrontSettings, StorePolicy, ThemeSettings, toBusinessHours, toDayRows, toPolicies, toSocialFields,
  toSocialLinks, toTheme,
} from './storefront-settings';
import {
  activeProductRows, editorSections, EditorSection, isArranged, PRODUCT_ROWS_MAX, toHomepageSection,
} from './storefront-sections';

/** The API takes a full https address only, because shoppers follow it. */
const WEB_ADDRESS = /^\s*https:\/\/[^\s/]+\S*\s*$/i;
const HEX_COLOR = /^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;

/** The two requests behind the Save button. Each can fail on its own. */
type Part = 'details' | 'look';

/**
 * Everything customers see of a store, on one page: logo, name and texts, colours, opening hours,
 * social links, policies and the home page. One Save button sends only what changed; the logo is
 * saved when it is chosen.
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
  readonly headerStyles = HEADER_STYLES;
  readonly platforms = SOCIAL_PLATFORMS;

  code: string;
  store: any;
  loading = false;
  loadFailed = false;
  saving = false;
  details: UntypedFormGroup;
  form: UntypedFormGroup;
  /** The home page sections being edited, in order. */
  sections: EditorSection[] = [];
  savedSections: any[] = [];
  /** True when the store had saved from this editor before; else the editor shows the default layout. */
  arranged = false;
  sectionsChanged = false;
  saved = false;
  /** Why a part was not saved, in words. */
  problems: Partial<Record<Part, string>> = {};
  uploading = false;
  logoError = '';

  private loadedTheme: ThemeSettings | null = null;
  private loadedLinks: SocialLink[] = [];

  constructor(
    private storeService: StoreService,
    private currentStore: CurrentStoreService,
    private confirm: ConfirmService,
    private fb: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private activatedRoute: ActivatedRoute,
  ) {
    this.fillDetails({});
    this.fill({});
  }

  get theme(): UntypedFormGroup {
    return this.form.get('theme') as UntypedFormGroup;
  }

  get days(): UntypedFormArray {
    return this.form.get('days') as UntypedFormArray;
  }

  get social(): UntypedFormGroup {
    return this.form.get('social') as UntypedFormGroup;
  }

  get policies(): UntypedFormArray {
    return this.form.get('policies') as UntypedFormArray;
  }

  /** The kinds of policy the store has none of yet. */
  get missingPolicies(): string[] {
    const used = this.policies.value.map((policy: StorePolicy) => policy.policyType.toUpperCase());
    return POLICY_TYPES.filter(type => !used.includes(type));
  }

  get logo(): string {
    return imageSrc(this.store?.logo?.path);
  }

  get liveUrl(): string {
    return this.currentStore.liveUrl(this.store);
  }

  /** The store as it stands in the form, saved or not. */
  get previewStore(): PreviewStore {
    const { name, shortDescription, description, coverImageUrl } = this.details.value;
    return {
      name, shortDescription, description, cover: coverImageUrl, logo: this.logo, phone: this.store?.phone || '',
    };
  }

  get lookChanged(): boolean {
    return this.form.dirty || this.sectionsChanged;
  }

  get dirty(): boolean {
    return this.details.dirty || this.lookChanged;
  }

  /** The browser's own question before a reload or a closed tab. */
  @HostListener('window:beforeunload', ['$event'])
  beforeUnload(event: Event) {
    if (this.dirty) {
      event.preventDefault();
    }
  }

  ngOnInit() {
    this.code = this.activatedRoute.snapshot.paramMap.get('code');
    this.load();
  }

  load() {
    this.loading = true;
    this.loadFailed = false;
    forkJoin([
      this.storeService.getStore(this.code),
      this.storeService.getStorefrontSettings(this.code),
    ]).subscribe({
      next: ([store, settings]) => {
        this.store = store;
        this.fillDetails(store);
        this.fill(settings || {});
        this.loading = false;
      },
      error: () => {
        this.loadFailed = true;
        this.loading = false;
      },
    });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return !this.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  /** The colour picker needs a full colour; an empty or short value shows white. */
  swatch(field: string): string {
    const value = this.theme.get(field).value;
    return /^#[0-9a-fA-F]{6}$/.test(value) ? value : '#ffffff';
  }

  pickColor(field: string, event: Event) {
    this.theme.get(field).setValue((event.target as HTMLInputElement).value);
    this.theme.get(field).markAsDirty();
  }

  pickCover(path: string) {
    this.details.get('coverImageUrl').setValue(path);
    this.details.get('coverImageUrl').markAsDirty();
  }

  addPolicy(type: string) {
    this.policies.push(this.policyRow({
      policyType: type, title: this.translate.instant('STOREFRONT.POLICY_' + type), content: '', active: true,
    }));
    this.policies.markAsDirty();
  }

  removePolicy(index: number) {
    this.policies.removeAt(index);
    this.policies.markAsDirty();
  }

  incomplete(): number[] {
    return incompleteDays(this.days.value);
  }

  // ---- the logo: saved at once ----

  pickLogo(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    input.value = '';
    if (!file) {
      return;
    }
    const check = checkFile(file, 'brand');
    this.logoError = check.error ? this.translate.instant('STOREFRONT.' + check.error) : '';
    if (!check.error) {
      this.changeLogo(this.storeService.addStoreLogo(this.code, file), 'STORE_BRANDING.LOGO_SAVED');
    }
  }

  removeLogo() {
    this.confirm.ask({
      heading: 'STOREFRONT.REMOVE_LOGO', text: 'STOREFRONT.REMOVE_LOGO_TEXT', confirm: 'STOREFRONT.REMOVE_LOGO',
      danger: true,
    }).subscribe(sure => {
      if (sure) {
        this.logoError = '';
        this.changeLogo(this.storeService.removeStoreLogo(this.code), 'STORE_BRANDING.LOGO_REMOVED');
      }
    });
  }

  // ---- saving ----

  save() {
    this.details.markAllAsTouched();
    this.form.markAllAsTouched();
    if (activeProductRows(this.sections) > PRODUCT_ROWS_MAX) {
      this.toastr.error(this.translate.instant('STOREFRONT.TOO_MANY_ROWS', { max: PRODUCT_ROWS_MAX }));
      return;
    }
    if (this.details.invalid || this.form.invalid || this.incomplete().length) {
      this.toastr.error(this.translate.instant('STOREFRONT.FIX_ERRORS'));
      return;
    }
    const calls = [
      ...(this.details.dirty ? [this.saveDetails()] : []),
      ...(this.lookChanged ? [this.saveLook()] : []),
    ];
    if (!calls.length) {
      return;
    }
    this.saving = true;
    this.saved = false;
    this.problems = {};
    // one after the other: both write the same store row, and the later answer would undo the earlier
    concat(...calls).pipe(toArray()).subscribe(results => {
      this.saving = false;
      this.saved = results.every(done => done);
      if (this.saved) {
        this.toastr.success(this.translate.instant('STOREFRONT.SAVED'));
      }
    });
  }

  private saveDetails(): Observable<boolean> {
    const { name, shortDescription, description, coverImageUrl } = this.details.value;
    return this.part('details', this.storeService.changeProfile(this.code, name.trim(),
      { shortDescription: shortDescription.trim(), description: description.trim(), coverImageUrl }), () => {
      this.store = {
        ...this.store, name: name.trim(),
        profile: { ...this.store?.profile, shortDescription, description, coverImageUrl },
      };
      this.details.markAsPristine();
      this.refreshHeader();
    });
  }

  private saveLook(): Observable<boolean> {
    const body: StorefrontSettings = {
      themeConfig: toTheme(this.loadedTheme, this.theme.value),
      businessHours: toBusinessHours(this.days.value),
      // an untouched home page goes back as it came, so saving a colour does not arrange the page
      homepageSections: this.sectionsChanged ? this.sections.map(toHomepageSection) : this.savedSections,
      // these are left out when untouched, and the store keeps what it has
      ...(this.policies.dirty ? { policies: toPolicies(this.policies.value) } : {}),
      ...(this.social.dirty ? { socialLinks: toSocialLinks(this.loadedLinks, this.social.value) } : {}),
    };
    return this.part('look', this.storeService.updateStorefrontSettings(this.code, body),
      settings => this.fill(settings || {}));
  }

  private part(name: Part, call: Observable<any>, done: (answer: any) => void): Observable<boolean> {
    return call.pipe(
      map(answer => {
        done(answer);
        return true;
      }),
      catchError(error => {
        this.problems[name] = error?.error?.message || this.translate.instant('STOREFRONT.SAVE_FAILED');
        return of(false);
      }),
    );
  }

  private changeLogo(call: Observable<any>, message: string) {
    this.uploading = true;
    call.subscribe({
      next: () => {
        this.toastr.success(this.translate.instant(message));
        this.storeService.getStore(this.code).subscribe({
          next: store => {
            this.store = { ...this.store, logo: store?.logo };
            this.uploading = false;
          },
          error: () => this.uploading = false,
        });
        this.refreshHeader();
      },
      error: error => {
        this.uploading = false;
        this.logoError = error?.error?.message || this.translate.instant('STOREFRONT.IMAGE_FAILED');
      },
    });
  }

  /** The header and dashboard show the signed-in user's own store. */
  private refreshHeader() {
    if (this.code === localStorage.getItem('merchant')) {
      this.currentStore.refresh().subscribe({ error: () => { } });
    }
  }

  private fillDetails(store: any) {
    const profile = store.profile || {};
    this.details = this.fb.group({
      name: [store.name || '', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
      shortDescription: [profile.shortDescription || '', Validators.maxLength(500)],
      description: [profile.description || ''],
      coverImageUrl: [profile.coverImageUrl || ''],
    });
  }

  private policyRow(policy: StorePolicy): UntypedFormGroup {
    return this.fb.group({
      policyType: [policy.policyType],
      title: [policy.title || '', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(255)]],
      content: [policy.content || '', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(20000)]],
      active: [policy.active !== false],
    });
  }

  private fill(settings: StorefrontSettings) {
    this.loadedTheme = settings.themeConfig || null;
    this.loadedLinks = settings.socialLinks || [];
    const links = toSocialFields(this.loadedLinks);
    const theme = this.loadedTheme || {};
    this.form = this.fb.group({
      theme: this.fb.group({
        ...COLOR_FIELDS.reduce((fields, name) =>
          ({ ...fields, [name]: [theme[name] || '', Validators.pattern(HEX_COLOR)] }), {}),
        fontFamily: [theme.fontFamily || ''],
        borderRadius: [theme.borderRadius || ''],
        headerStyle: [theme.headerStyle || ''],
      }),
      days: this.fb.array(toDayRows(settings.businessHours).map(day => this.fb.group(day))),
      social: this.fb.group(SOCIAL_PLATFORMS.reduce((fields, name) =>
        ({ ...fields, [name]: [links[name], [Validators.pattern(WEB_ADDRESS), Validators.maxLength(500)]] }), {})),
      policies: this.fb.array((settings.policies || []).map(policy => this.policyRow(policy))),
    });
    this.savedSections = settings.homepageSections || [];
    this.arranged = isArranged(this.savedSections);
    this.sections = editorSections(this.savedSections);
    this.sectionsChanged = false;
  }
}
