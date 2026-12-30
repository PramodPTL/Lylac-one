import { Component, Input, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../../services/erp.service';
import { asList } from '../../../shared/utils/as-list';
import { localDay } from '../../shared/local-day';

/**
 * The one list of GST tax classes and their dated rates for every pharmacy (GST fix plan phase 2, ADR 0054).
 * Platform users read it; those with platform.taxclasses.manage add classes and rates. A rate not yet in force
 * is corrected by adding it again on the same date; a rate in force can only be ended, today or later.
 */
@Component({
  selector: 'ngx-erp-platform-tax-classes',
  templateUrl: './erp-platform-tax-classes.component.html',
  styleUrls: ['../../erp-page.scss'],
  standalone: false,
})
export class ErpPlatformTaxClassesComponent implements OnInit {
  @Input() canManage = false;

  readonly categories = ['TAXABLE', 'NIL', 'EXEMPT'];
  classes: any[] = [];
  loading = false;
  newClass = { code: '', name: '', hsnPrefixes: '' };
  /** The class whose rate form is open, and that form. */
  rateFor: number = null;
  rate = { rate: 5, cessRate: 0, category: 'TAXABLE', effectiveFrom: localDay(), note: '' };

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.erp.getQuietly('/platform/tax-classes').subscribe(list => {
      this.classes = asList(list);
      this.loading = false;
    }, () => {
      this.classes = [];
      this.loading = false;
    });
  }

  /** True while a rate is not yet in force: adding a rate on its date corrects it. */
  future(r: any): boolean {
    return r.effectiveFrom > localDay();
  }

  /** True while a rate is in force or still to come, so it can be ended. */
  open(r: any): boolean {
    return !r.effectiveTo || r.effectiveTo >= localDay();
  }

  addClass() {
    const body = { ...this.newClass, hsnPrefixes: this.newClass.hsnPrefixes.trim() || null };
    this.erp.postQuietly('/platform/tax-classes', body)
      .subscribe(() => {
        this.newClass = { code: '', name: '', hsnPrefixes: '' };
        this.toastr.success(this.translate.instant('ERP.SAVED'));
        this.load();
      }, e => this.fail(e));
  }

  openRate(classId: number) {
    this.rateFor = this.rateFor === classId ? null : classId;
    this.rate = { rate: 5, cessRate: 0, category: 'TAXABLE', effectiveFrom: localDay(), note: '' };
  }

  addRate() {
    const body = { ...this.rate, rate: this.rate.category === 'TAXABLE' ? this.rate.rate : 0,
      note: this.rate.note.trim() || null };
    this.erp.postQuietly(`/platform/tax-classes/${this.rateFor}/rates`, body).subscribe(() => {
      this.rateFor = null;
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.fail(e));
  }

  endRate(r: any, to: string) {
    if (!to) {
      return;
    }
    this.erp.postQuietly(`/platform/tax-classes/rates/${r.id}/end`, { effectiveTo: to }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.fail(e));
  }

  private fail(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
