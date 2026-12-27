import { Component, OnInit } from '@angular/core';
import {
  AbstractControl, UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators,
} from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Observable, of } from 'rxjs';

import { SecurityService } from '../../shared/services/security.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../services/store.service';
import {
  DeliveryConfig, DeliveryZone, EMPTY_CONFIG, EMPTY_ZONE, duplicatePostalCodes, toDeliverySettingsBody,
} from './delivery-settings';

/** Same limits as the API (StoreDeliverySettingsFacade). */
const MAX_AMOUNT = 9999999;
const MAX_ZONES = 500;
const AMOUNT = [Validators.min(0), Validators.max(MAX_AMOUNT), Validators.pattern(/^\d+(\.\d{1,2})?$/)];
const MINUTES = [Validators.min(0), Validators.pattern(/^\d+$/)];

/** The shortest delivery time can't be longer than the longest. */
function minNotAboveMax(group: AbstractControl): ValidationErrors | null {
  const min = group.get('estimatedDeliveryMin')?.value;
  const max = group.get('estimatedDeliveryMax')?.value;
  if (min === null || min === '' || max === null || max === '' || min === undefined || max === undefined) {
    return null;
  }
  return Number(min) > Number(max) ? { minAboveMax: true } : null;
}

/**
 * A store's delivery settings and PIN code zones (ADR 0020).
 * Reads and saves through /api/v1/private/store/{code}/delivery.
 */
@Component({
  selector: 'ngx-store-delivery',
  templateUrl: './store-delivery.component.html',
  styleUrls: ['./store-delivery.component.scss'],
  standalone: false,
})
export class StoreDeliveryComponent implements OnInit {
  code: string;
  /** A platform admin comes from a store's page, everybody else from the settings. */
  back = { link: ['/pages/store-management/settings'], label: 'NAV.SETTINGS' };
  loading = false;
  saving = false;
  loadFailed = false;
  readonly maxZones = MAX_ZONES;
  readonly amounts = [
    { name: 'deliveryCharge', label: 'DELIVERY_CHARGE' },
    { name: 'minimumOrderAmount', label: 'MINIMUM_ORDER' },
    { name: 'freeDeliveryAbove', label: 'FREE_ABOVE' },
  ];
  readonly minutes = [
    { name: 'estimatedDeliveryMin', label: 'ETA_MIN' },
    { name: 'estimatedDeliveryMax', label: 'ETA_MAX' },
  ];
  readonly switches = [
    { name: 'deliveryEnabled', label: 'DELIVERY_ENABLED' },
    { name: 'pickupEnabled', label: 'PICKUP_ENABLED' },
    { name: 'sameDayDelivery', label: 'SAME_DAY' },
    { name: 'expressDelivery', label: 'EXPRESS' },
  ];

  form: UntypedFormGroup;

  constructor(
    private storeService: StoreService,
    private formBuilder: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private confirm: ConfirmService,
    private securityService: SecurityService,
    private activatedRoute: ActivatedRoute,
  ) {
    this.form = this.formBuilder.group({
      deliveryConfig: this.configGroup(EMPTY_CONFIG),
      deliveryZones: this.formBuilder.array([]),
    });
  }

  ngOnInit() {
    this.code = this.activatedRoute.snapshot.paramMap.get('code');
    if (this.securityService.isSuperAdmin()) {
      this.back = { link: ['/pages/store-management/store', this.code], label: 'STORES.DETAILS' };
    }
    this.load();
  }

  load() {
    this.loading = true;
    this.loadFailed = false;
    this.storeService.getDeliverySettings(this.code)
      .subscribe(settings => {
        this.fill(settings?.deliveryConfig || EMPTY_CONFIG, settings?.deliveryZones || []);
        this.loading = false;
      }, () => {
        this.loadFailed = true;
        this.loading = false;
      });
  }

  get config(): UntypedFormGroup {
    return <UntypedFormGroup>this.form.get('deliveryConfig');
  }

  get zones(): UntypedFormArray {
    return <UntypedFormArray>this.form.get('deliveryZones');
  }

  get duplicateCodes(): string[] {
    return duplicatePostalCodes(this.zones.value);
  }

  addZone() {
    if (this.zones.length >= MAX_ZONES) {
      return;
    }
    this.zones.push(this.zoneGroup(EMPTY_ZONE));
    this.form.markAsDirty();
  }

  removeZone(index: number) {
    this.zones.removeAt(index);
    this.form.markAsDirty();
  }

  /** Shows an error under a field only once the admin has touched it. */
  showError(control: AbstractControl | null): boolean {
    return !!control && control.invalid && (control.dirty || control.touched);
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.duplicateCodes.length > 0) {
      this.toastr.error(this.translate.instant('STORE_DELIVERY.FIX_ERRORS'));
      return;
    }
    this.saving = true;
    this.storeService.updateDeliverySettings(this.code, toDeliverySettingsBody(this.form.value))
      .subscribe(saved => {
        this.fill(saved?.deliveryConfig || EMPTY_CONFIG, saved?.deliveryZones || []);
        this.saving = false;
        this.toastr.success(this.translate.instant('STORE_DELIVERY.SAVED'));
      }, error => {
        this.saving = false;
        const message = error?.error?.message;
        this.toastr.error(message || this.translate.instant('STORE_DELIVERY.SAVE_FAILED'));
      });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return !this.form.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  private fill(config: DeliveryConfig, zones: DeliveryZone[]) {
    this.form.setControl('deliveryConfig', this.configGroup(config));
    this.form.setControl('deliveryZones', this.formBuilder.array(zones.map(z => this.zoneGroup(z))));
    this.form.markAsPristine();
  }

  private configGroup(c: DeliveryConfig): UntypedFormGroup {
    return this.formBuilder.group({
      deliveryEnabled: [!!c.deliveryEnabled],
      pickupEnabled: [!!c.pickupEnabled],
      deliveryRadiusKm: [c.deliveryRadiusKm, AMOUNT],
      deliveryCharge: [c.deliveryCharge, AMOUNT],
      minimumOrderAmount: [c.minimumOrderAmount, AMOUNT],
      freeDeliveryAbove: [c.freeDeliveryAbove, AMOUNT],
      estimatedDeliveryMin: [c.estimatedDeliveryMin, MINUTES],
      estimatedDeliveryMax: [c.estimatedDeliveryMax, MINUTES],
      sameDayDelivery: [!!c.sameDayDelivery],
      expressDelivery: [!!c.expressDelivery],
    }, { validators: minNotAboveMax });
  }

  private zoneGroup(z: DeliveryZone): UntypedFormGroup {
    return this.formBuilder.group({
      zoneName: [z.zoneName || '', [Validators.required, Validators.maxLength(150)]],
      postalCode: [z.postalCode || '', [Validators.required, Validators.maxLength(15)]],
      deliveryCharge: [z.deliveryCharge, AMOUNT],
      minimumOrderAmount: [z.minimumOrderAmount, AMOUNT],
      freeDeliveryAbove: [z.freeDeliveryAbove, AMOUNT],
      estimatedDeliveryMin: [z.estimatedDeliveryMin, MINUTES],
      estimatedDeliveryMax: [z.estimatedDeliveryMax, MINUTES],
      active: [z.active !== false],
    }, { validators: minNotAboveMax });
  }
}
