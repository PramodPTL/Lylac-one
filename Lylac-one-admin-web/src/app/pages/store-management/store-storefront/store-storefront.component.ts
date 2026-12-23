import { Component, OnInit } from '@angular/core';
import { AbstractControl, UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { StoreService } from '../services/store.service';
import {
  COLOR_FIELDS, CORNERS, FONTS, HomepageSection, incompleteDays, SECTION_TYPES, StorefrontSettings,
  ThemeSettings, toBusinessHours, toDayRows, toSection, toSectionRow, toTheme,
} from './storefront-settings';

const HEX_COLOR = /^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;
const MAX_SECTIONS = 30;

/** A store's theme, opening hours and home page sections, as its shoppers see them. */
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
  private loadedTheme: ThemeSettings | null = null;

  constructor(
    private storeService: StoreService,
    private fb: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private router: Router,
    private activatedRoute: ActivatedRoute,
  ) {
    this.fill({});
  }

  get theme(): UntypedFormGroup {
    return this.form.get('theme') as UntypedFormGroup;
  }

  get days(): UntypedFormArray {
    return this.form.get('days') as UntypedFormArray;
  }

  get sections(): UntypedFormArray {
    return this.form.get('sections') as UntypedFormArray;
  }

  ngOnInit() {
    this.code = this.activatedRoute.snapshot.paramMap.get('code');
    this.load();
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

  /** The listed types, plus a stored type this screen does not know, so it is not lost. */
  typesFor(section: AbstractControl): string[] {
    const current = section.get('sectionType').value;
    return SECTION_TYPES.includes(current) ? SECTION_TYPES : [...SECTION_TYPES, current];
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

  addSection() {
    if (this.sections.length >= MAX_SECTIONS) {
      return;
    }
    this.sections.push(this.sectionGroup({ sectionType: this.sections.length ? 'BANNER' : 'HERO' }));
    this.form.markAsDirty();
  }

  removeSection(index: number) {
    this.sections.removeAt(index);
    this.form.markAsDirty();
  }

  moveSection(index: number, step: number) {
    const section = this.sections.at(index);
    this.sections.removeAt(index);
    this.sections.insert(index + step, section);
    this.form.markAsDirty();
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid || incompleteDays(this.days.value).length) {
      this.toastr.error(this.translate.instant('STOREFRONT.FIX_ERRORS'));
      return;
    }
    const body: StorefrontSettings = {
      themeConfig: toTheme(this.loadedTheme, this.theme.value),
      businessHours: toBusinessHours(this.days.value),
      homepageSections: this.sections.value.map(toSection),
    };
    this.saving = true;
    this.storeService.updateStorefrontSettings(this.code, body).subscribe({
      next: saved => {
        this.fill(saved || {});
        this.saving = false;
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
      sections: this.fb.array((settings.homepageSections || []).map(section => this.sectionGroup(section))),
    });
  }

  private sectionGroup(section: HomepageSection): UntypedFormGroup {
    const row = toSectionRow(section);
    return this.fb.group({
      sectionType: [row.sectionType, Validators.required],
      title: [row.title, Validators.maxLength(255)],
      subtitle: [row.subtitle, Validators.maxLength(500)],
      // the storefront loads pictures over https only
      imageUrl: [row.imageUrl, [Validators.maxLength(500), Validators.pattern(/^https:\/\/\S+$/)]],
      buttonText: [row.buttonText, Validators.maxLength(60)],
      offerCode: [row.offerCode, Validators.maxLength(40)],
      features: [row.features],
      active: [row.active],
      configuration: [row.configuration],
    });
  }
}
