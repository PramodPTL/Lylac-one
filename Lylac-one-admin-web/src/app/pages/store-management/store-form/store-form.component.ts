import { Component, EventEmitter, Input, OnChanges, OnInit, Output } from '@angular/core';
import { UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { forkJoin, Observable, of } from 'rxjs';
import { finalize, switchMap } from 'rxjs/operators';

import { ConfigService } from '../../shared/services/config.service';
import { SecurityService } from '../../shared/services/security.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { asList } from '../../shared/utils/as-list';
import { validators } from '../../shared/validation/validators';
import { StoreService } from '../services/store.service';

/**
 * A store's own data: contact, address, licences, languages and units. Without a store it makes a new
 * one. The texts and pictures customers see are edited on the storefront page.
 */
@Component({
  selector: 'ngx-store-form',
  templateUrl: './store-form.component.html',
  styleUrls: ['./store-form.component.scss'],
  standalone: false,
})
export class StoreFormComponent implements OnInit, OnChanges {
  /** The store as the API returned it; none for a new store. */
  @Input() store: any;
  /** Chooses the words: a store, or a retailer that has stores below it. */
  @Input() kind: 'STORE' | 'RETAILER' = 'STORE';
  /** The code of the store that was made or changed. */
  @Output() saved = new EventEmitter<string>();

  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();

  form: UntypedFormGroup;
  loading = true;
  failed = false;
  saving = false;
  codeTaken = false;

  countries: any[] = [];
  provinces: any[] = [];
  currencies: any[] = [];
  weights: string[] = [];
  sizes: string[] = [];
  languages: string[] = [];
  /** Stores that may be chosen as the parent (platform admin). */
  retailers: any[] = [];

  constructor(
    private fb: UntypedFormBuilder,
    private configService: ConfigService,
    private storeService: StoreService,
    private securityService: SecurityService,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  get isNew(): boolean {
    return !this.store?.id;
  }

  get dirty(): boolean {
    return !!this.form?.dirty;
  }

  /** The stored state, when it is not one of the country's list: it must stay visible and be kept. */
  get otherProvince(): string {
    const value = this.form.get('address.stateProvince').value;
    return value && !this.provinces.some(p => p.code === value) ? value : '';
  }

  ngOnChanges() {
    this.fill(this.store || {});
  }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    forkJoin([
      this.configService.getListOfCountries(),
      this.configService.getListOfSupportedCurrency(),
      this.configService.getWeightAndSizes(),
      // only the platform admin may choose a parent; store staff may not even read this list
      this.isSuperAdmin ? this.storeService.getListOfStores({ page: 0, count: 200 }) : of(null),
      // a new store starts with the country, currency, languages and units of the signed-in store
      this.isNew ? this.storeService.getStore(localStorage.getItem('merchant')) : of(null),
    ]).subscribe({
      next: ([countries, currencies, measures, stores, own]) => {
        this.countries = asList(countries);
        this.currencies = asList(currencies);
        this.weights = asList(measures?.weights);
        this.sizes = asList(measures?.measures);
        this.retailers = asList<any>(stores?.data).filter(s => s.retailer && s.code !== this.store?.code);
        if (own) {
          this.fill({
            address: { country: own.address?.country, stateProvince: own.address?.stateProvince },
            supportedLanguages: own.supportedLanguages,
            defaultLanguage: own.defaultLanguage,
            currency: own.currency,
            currencyFormatNational: own.currencyFormatNational,
            weight: own.weight,
            dimension: own.dimension,
          });
        }
        this.loading = false;
      },
      error: () => {
        this.failed = true;
        this.loading = false;
      },
    });
  }

  wrong(path: string, error?: string): boolean {
    const control = this.form.get(path);
    return control.touched && (error ? control.hasError(error) : control.invalid);
  }

  /** Another country has other states, so the chosen one no longer applies. */
  countryChosen() {
    this.form.get('address.stateProvince').setValue('');
    this.loadProvinces();
  }

  hasLanguage(code: string): boolean {
    return this.form.get('supportedLanguages').value.includes(code);
  }

  toggleLanguage(code: string) {
    const control = this.form.get('supportedLanguages');
    control.setValue(this.hasLanguage(code) ? control.value.filter(c => c !== code) : [...control.value, code]);
    control.markAsDirty();
    control.markAsTouched();
  }

  /** A retailer is the top of its group, so it has no parent. */
  parentAllowed() {
    const parent = this.form.get('retailerStore');
    if (this.isSuperAdmin && !this.form.get('retailer').value) {
      parent.enable();
    } else {
      parent.disable();
    }
  }

  checkCode() {
    const code = this.form.get('code');
    this.codeTaken = false;
    if (this.isNew && code.valid) {
      this.storeService.checkIfStoreExist(code.value).subscribe(res => this.codeTaken = !!res?.exists);
    }
  }

  /** For the page's leave question. */
  canLeave(): Observable<boolean> {
    return !this.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.toastr.error(this.translate.instant('STORE_FORM.FIX_ERRORS'));
      return;
    }
    this.saving = true;
    const body = this.body();
    const call = this.isNew
      ? this.storeService.checkIfStoreExist(body.code).pipe(
        switchMap(res => res?.exists ? of('taken') : this.storeService.createStore(body)))
      : this.storeService.updateStore(body);
    // a refusal is reported by the global error interceptor
    call.pipe(finalize(() => this.saving = false)).subscribe({
      next: answer => {
        this.codeTaken = answer === 'taken';
        if (this.codeTaken) {
          this.toastr.error(this.translate.instant('COMMON.CODE_EXISTS'));
          return;
        }
        this.form.markAsPristine();
        this.toastr.success(this.translate.instant(`STORE_FORM.${this.kind}_${this.isNew ? 'CREATED' : 'UPDATED'}`));
        this.saved.emit(body.code);
      },
      error: () => { },
    });
  }

  private body(): any {
    // disabled controls are not part of `value`: the web address and the parent a user may not change
    const { slug, retailerStore, ...value } = this.form.value;
    return {
      ...value,
      name: value.name.trim(),
      // an empty web address is left out: a new store gets one made from its code, a stored one keeps its own
      ...(slug ? { slug } : {}),
      ...(retailerStore ? { retailerStore } : {}),
    };
  }

  private loadProvinces() {
    const country = this.form.get('address.country').value;
    this.provinces = [];
    if (country) {
      this.configService.getListOfZonesProvincesByCountry(country).subscribe({
        next: provinces => this.provinces = asList(provinces),
        // the state can then be typed
        error: () => { },
      });
    }
  }

  private fill(store: any) {
    const profile = store.profile || {};
    const address = store.address || {};
    const languages = asList<any>(store.supportedLanguages).map(l => l.code);
    this.languages = [...new Set([...this.configService.getListOfGlobalLanguages().map(l => l.code), ...languages])];
    this.form = this.fb.group({
      name: [store.name || '', [Validators.required, Validators.pattern(/\S/)]],
      code: [store.code || '', [Validators.required, Validators.pattern(validators.alphanumeric)]],
      // the store's address on the storefront, /<slug> (ADR 0006); changing it breaks links, so only the platform may
      slug: [{ value: profile.slug || '', disabled: !this.isSuperAdmin },
        [Validators.minLength(2), Validators.maxLength(60), Validators.pattern(/^[a-z0-9]+(-[a-z0-9]+)*$/)]],
      phone: [store.phone || '', Validators.required],
      email: [store.email || '', [Validators.required, Validators.pattern(validators.emailPattern)]],
      address: this.fb.group({
        address: [address.address || '', Validators.required],
        city: [address.city || '', Validators.required],
        postalCode: [address.postalCode || '', Validators.required],
        country: [address.country || '', Validators.required],
        stateProvince: [address.stateProvince || ''],
      }),
      supportedLanguages: [languages, Validators.required],
      defaultLanguage: [store.defaultLanguage || '', Validators.required],
      currency: [store.currency || ''],
      currencyFormatNational: [store.currencyFormatNational ?? true],
      weight: [store.weight || '', Validators.required],
      dimension: [store.dimension || '', Validators.required],
      inBusinessSince: [store.inBusinessSince || new Date().toISOString().slice(0, 10)],
      useCache: [!!store.useCache],
      retailer: [!!store.retailer],
      retailerStore: [store.parent?.code || ''],
      // the API leaves a profile field alone when it is null or missing
      profile: this.fb.group({
        supportEmail: [profile.supportEmail || '', Validators.pattern(validators.emailPattern)],
        whatsappNumber: [profile.whatsappNumber || '', Validators.maxLength(30)],
        pharmacyLicenseNumber: [profile.pharmacyLicenseNumber || '', Validators.maxLength(100)],
        drugLicenseNumber: [profile.drugLicenseNumber || '', Validators.maxLength(100)],
        gstNumber: [profile.gstNumber || '', Validators.maxLength(30)],
        fssaiNumber: [profile.fssaiNumber || '', Validators.pattern(/^\d{14}$/)],
        licenseExpiryDate: [profile.licenseExpiryDate || ''],
        latitude: [profile.latitude ?? null, [Validators.min(-90), Validators.max(90)]],
        longitude: [profile.longitude ?? null, [Validators.min(-180), Validators.max(180)]],
        acceptingOrders: [profile.acceptingOrders !== false],
      }),
    });
    this.parentAllowed();
    this.loadProvinces();
  }
}
