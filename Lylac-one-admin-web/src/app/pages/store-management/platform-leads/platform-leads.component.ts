import { Component, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { CrudService } from '../../shared/services/crud.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';

export const LEAD_STATUSES = ['NEW', 'CONTACTED', 'DEMO_DONE', 'JOINED', 'CLOSED'] as const;
export type LeadStatus = typeof LEAD_STATUSES[number];

export interface PharmacyLead {
  id: number;
  name: string;
  pharmacyName: string;
  city: string;
  phone: string;
  bestTime: 'ANY' | 'MORNING' | 'AFTERNOON' | 'EVENING';
  status: LeadStatus;
  note?: string | null;
  createdAt: string;
}

const TONES: Record<LeadStatus, Tone> = {
  NEW: 'pending', CONTACTED: 'info', DEMO_DONE: 'info', JOINED: 'success', CLOSED: 'neutral',
};

/**
 * Pharmacies that asked for a demo on Lylac-One's website (brand site plan, module 3.2): call them,
 * note what was said and move the request on. Platform admin only; the API refuses everyone else.
 */
@Component({
  selector: 'ngx-platform-leads',
  templateUrl: './platform-leads.component.html',
  styleUrls: ['./platform-leads.component.scss'],
  standalone: false,
})
export class PlatformLeadsComponent implements OnInit {
  loading = true;
  loadFailed = false;
  saving = false;
  status: LeadStatus | '' = '';
  leads: PharmacyLead[] = [];
  /** The page shown (from 1), its size and the number of requests on all pages (ADR 0050). */
  page = 1;
  perPage = 20;
  total = 0;
  readonly pageSizes = [20, 50, 100];
  readonly statuses = LEAD_STATUSES;
  readonly columns: DataColumn[] = [
    { key: 'pharmacyName', title: 'LEADS.PHARMACY' },
    { key: 'phone', title: 'LEADS.PHONE' },
    { key: 'status', title: 'LEADS.STATUS' },
    { key: 'createdAt', title: 'LEADS.SENT', type: 'datetime' },
  ];
  open: PharmacyLead | null = null;
  form: { status: LeadStatus; note: string } = { status: 'NEW', note: '' };

  constructor(
    private crud: CrudService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {}

  get dirty(): boolean {
    return !!this.open && (this.form.status !== this.open.status || this.form.note !== (this.open.note || ''));
  }

  ngOnInit() {
    this.load();
  }

  load(page = this.page) {
    this.page = Math.max(1, page);
    this.loading = true;
    this.loadFailed = false;
    const params: any = { page: this.page - 1, count: this.perPage };
    if (this.status) {
      params.status = this.status;
    }
    this.crud.get('/v1/private/platform/leads', params).subscribe(res => {
      const total = Number(res?.recordsTotal) || 0;
      const last = Math.max(1, Math.ceil(total / this.perPage));
      // a change of status can leave fewer pages than the one shown
      if (!(res?.leads || []).length && this.page > last) {
        this.load(last);
        return;
      }
      this.leads = res?.leads || [];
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

  tone(lead: PharmacyLead): Tone {
    return TONES[lead.status];
  }

  edit(lead: PharmacyLead) {
    this.open = lead;
    this.form = { status: lead.status, note: lead.note || '' };
  }

  close() {
    this.open = null;
  }

  save() {
    if (this.saving || !this.open) {
      return;
    }
    this.saving = true;
    this.crud.patch(`/v1/private/platform/leads/${this.open.id}`, this.form).subscribe(() => {
      this.saving = false;
      this.close();
      this.toastr.success(this.translate.instant('LEADS.SAVED'));
      this.load();
    }, () => {
      this.saving = false;
      this.toastr.error(this.translate.instant('LEADS.NOT_SAVED'));
    });
  }
}
