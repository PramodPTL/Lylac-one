import { Component, OnInit } from '@angular/core';
import { UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { CrudService } from '../../shared/services/crud.service';
import { StorageService } from '../../shared/services/storage.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn, RowAction } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';
import {
  Offer, WorkedExample, indiaMinute, offerProblem, toOfferBody, usesLabel, workedExample,
} from './offer-form';

/**
 * A pharmacy's offer codes (storefront plan R3, §9.2 and §8.8). Shown only while the offers switch
 * is on (ADR 0044). An offer that has been used keeps its code, value, minimum, maximum and
 * categories; it can be ended and a new one created.
 */
@Component({
  selector: 'ngx-store-offers',
  templateUrl: './store-offers.component.html',
  styleUrls: ['./store-offers.component.scss'],
  standalone: false,
})
export class StoreOffersComponent implements OnInit {
  enabled = false;
  loading = true;
  saving = false;
  loadFailed = false;
  offers: Offer[] = [];
  /** The page shown (from 1), its size and the number of offers on all pages (ADR 0050). */
  page = 1;
  perPage = 20;
  total = 0;
  /** The API returns at most 50 offers a page. */
  readonly pageSizes = [10, 20, 50];
  categories: { id: number; name: string }[] = [];
  editing: Offer | null = null;
  creating = false;
  form: UntypedFormGroup;
  /** Translation key of what is wrong with the form as a whole. */
  problem: string | null = null;
  usesLabel = usesLabel;
  readonly columns: DataColumn[] = [
    { key: 'code', title: 'OFFERS.CODE' },
    { key: 'title', title: 'OFFERS.OFFER_TITLE' },
    { key: 'value', title: 'OFFERS.VALUE' },
    { key: 'endsAt', title: 'OFFERS.ENDS', type: 'datetime' },
    { key: 'uses', title: 'OFFERS.USES' },
    { key: 'status', title: 'OFFERS.STATUS' },
  ];
  readonly actions: RowAction[] = [
    { id: 'end', label: 'OFFERS.END_NOW', when: (offer: Offer) => offer.status !== 'ENDED' },
  ];

  constructor(
    private crud: CrudService,
    private storage: StorageService,
    private features: StorefrontFeaturesService,
    private fb: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private confirm: ConfirmService,
  ) {
    this.form = this.fb.group({
      code: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9]{3,20}$/)]],
      title: ['', [Validators.required, Validators.maxLength(80)]],
      terms: ['', [Validators.maxLength(500)]],
      kind: ['PERCENT', Validators.required],
      value: [null, [Validators.required, Validators.min(0.01)]],
      minOrder: [null, [Validators.min(0)]],
      maxDiscount: [null, [Validators.min(0.01)]],
      startsAt: ['', Validators.required],
      endsAt: ['', Validators.required],
      totalLimit: [null, [Validators.min(1)]],
      customerLimit: [null, [Validators.min(1)]],
      categoryIds: [[]],
      status: ['ACTIVE'],
    });
  }

  get example(): WorkedExample | null {
    const v = this.form.value;
    return workedExample({ kind: v.kind, value: Number(v.value), minOrder: Number(v.minOrder) || null,
      maxDiscount: v.kind === 'FLAT' ? null : Number(v.maxDiscount) || null });
  }

  get moneyLocked(): boolean {
    return !!this.editing && (this.editing.usedCount || 0) > 0;
  }

  get open(): boolean {
    return this.creating || !!this.editing;
  }

  ngOnInit() {
    this.features.isOn('offers').subscribe(on => {
      this.enabled = on;
      if (on) {
        this.load();
        this.loadCategories();
      } else {
        this.loading = false;
      }
    });
  }

  load(page = this.page) {
    this.page = Math.max(1, page);
    this.loading = true;
    this.loadFailed = false;
    this.crud.get('/v1/private/offers', { count: this.perPage, page: this.page - 1 }).subscribe(res => {
      const total = Number(res?.recordsTotal) || 0;
      const last = Math.max(1, Math.ceil(total / this.perPage));
      // an offer ended or removed elsewhere can leave fewer pages than the one shown
      if (!(res?.offers || []).length && this.page > last) {
        this.load(last);
        return;
      }
      this.offers = res?.offers || [];
      this.total = total;
      this.loading = false;
    }, () => {
      this.loadFailed = true;
      this.loading = false;
    });
  }

  setPerPage(size: number) {
    this.perPage = size;
    this.load(1);
  }

  startCreate() {
    this.problem = null;
    this.editing = null;
    this.creating = true;
    const now = new Date();
    this.form.reset({ kind: 'PERCENT', status: 'ACTIVE', categoryIds: [],
      startsAt: indiaMinute(now), endsAt: indiaMinute(new Date(now.getTime() + 30 * 86400000)) });
    this.setLocked(false);
  }

  startEdit(offer: Offer) {
    this.problem = null;
    this.creating = false;
    this.editing = offer;
    this.form.reset({ ...offer, terms: offer.terms || '', categoryIds: offer.categoryIds || [] });
    this.setLocked((offer.usedCount || 0) > 0);
  }

  cancel() {
    this.editing = null;
    this.creating = false;
  }

  save() {
    this.form.markAllAsTouched();
    const body = toOfferBody(this.form.getRawValue());
    this.problem = offerProblem(body);
    if (this.problem) {
      return;
    }
    this.send(body, this.editing?.id);
  }

  endNow(offer: Offer) {
    this.confirm.ask({
      heading: 'OFFERS.END_HEADING', text: 'OFFERS.END_CONFIRM', confirm: 'OFFERS.END_NOW',
      params: { code: offer.code }, danger: true,
    }).subscribe(yes => {
      if (yes) {
        this.send(toOfferBody({ ...offer, status: 'ENDED' }), offer.id);
      }
    });
  }

  statusLabel(offer: Offer): string {
    return offer.status === 'ENDED' ? 'OFFERS.ENDED' : (offer.live ? 'OFFERS.LIVE' : 'OFFERS.NOT_LIVE');
  }

  statusTone(offer: Offer): Tone {
    return offer.status === 'ENDED' ? 'neutral' : (offer.live ? 'success' : 'pending');
  }

  showError(name: string): boolean {
    const control = this.form.get(name);
    return control.invalid && (control.touched || control.dirty);
  }

  isChosen(id: number): boolean {
    return (this.form.get('categoryIds').value || []).includes(id);
  }

  choose(id: number, on: boolean) {
    const control = this.form.get('categoryIds');
    const others = (control.value || []).filter((c: number) => c !== id);
    control.setValue(on ? [...others, id] : others);
    control.markAsDirty();
  }

  private send(body: Offer, id?: number) {
    this.saving = true;
    const call = id ? this.crud.put(`/v1/private/offers/${id}`, body) : this.crud.post('/v1/private/offers', body);
    call.subscribe(() => {
      this.saving = false;
      this.toastr.success(this.translate.instant('OFFERS.SAVED'));
      this.cancel();
      this.load();
    }, error => {
      this.saving = false;
      this.toastr.error(error?.error?.message || this.translate.instant('OFFERS.SAVE_FAILED'));
    });
  }

  private loadCategories() {
    this.crud.get('/v1/category', { count: 200, page: 0, lang: this.storage.getLanguage(),
      store: this.storage.getMerchant() }).subscribe(res => {
      const out: { id: number; name: string }[] = [];
      const walk = (list: any[], prefix: string) => (list || []).forEach(c => {
        const name = prefix + (c.description?.name || c.code);
        out.push({ id: c.id, name });
        walk(c.children, name + ' / ');
      });
      walk(res?.categories, '');
      this.categories = out;
    }, () => this.categories = []);
  }

  private setLocked(locked: boolean) {
    ['code', 'kind', 'value', 'minOrder', 'maxDiscount', 'categoryIds'].forEach(name => {
      const control = this.form.get(name);
      if (locked) {
        control.disable({ emitEvent: false });
      } else {
        control.enable({ emitEvent: false });
      }
    });
  }
}
