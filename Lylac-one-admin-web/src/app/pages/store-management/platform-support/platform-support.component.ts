import { Component, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { CrudService } from '../../shared/services/crud.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';

export const TICKET_STATUSES = ['NEW', 'IN_PROGRESS', 'WAITING', 'RESOLVED'] as const;
export type TicketStatus = typeof TICKET_STATUSES[number];

export interface TicketEntry {
  kind: 'REPLY' | 'NOTE';
  author: string;
  message: string;
  createdAt: string;
}

export interface SupportTicket {
  id: number;
  number: string;
  audience: 'CUSTOMER' | 'PHARMACY';
  topic: string;
  status: TicketStatus;
  name: string;
  phone: string;
  email?: string | null;
  pharmacyName?: string | null;
  orderNumber?: string | null;
  message?: string | null;
  createdAt: string;
  acknowledgeBy: string;
  acknowledgedAt?: string | null;
  acknowledgeLate: boolean;
  resolveBy: string;
  resolvedAt?: string | null;
  resolveLate: boolean;
  entries: TicketEntry[];
}

const TONES: Record<TicketStatus, Tone> = {
  NEW: 'pending', IN_PROGRESS: 'info', WAITING: 'neutral', RESOLVED: 'success',
};

/**
 * Lylac-One's support inbox (brand site plan, module 4.2): tickets from the website with both
 * deadlines, 48 hours to acknowledge and one month to resolve. Answers show to the visitor, notes
 * only here. Platform admin only; the API refuses everyone else.
 */
@Component({
  selector: 'ngx-platform-support',
  templateUrl: './platform-support.component.html',
  styleUrls: ['./platform-support.component.scss'],
  standalone: false,
})
export class PlatformSupportComponent implements OnInit {
  loading = true;
  loadFailed = false;
  saving = false;
  /** OPEN is every ticket that is not resolved, the oldest first. */
  status: TicketStatus | 'OPEN' | '' = 'OPEN';
  tickets: SupportTicket[] = [];
  /** The page shown (from 1), its size and the number of tickets on all pages (ADR 0050). */
  page = 1;
  perPage = 20;
  total = 0;
  readonly pageSizes = [20, 50, 100];
  readonly statuses = TICKET_STATUSES;
  readonly columns: DataColumn[] = [
    { key: 'number', title: 'SUPPORT.TICKET' },
    { key: 'name', title: 'SUPPORT.FROM' },
    { key: 'status', title: 'SUPPORT.STATUS' },
    { key: 'deadline', title: 'SUPPORT.DEADLINE' },
  ];
  open: SupportTicket | null = null;
  form: { status: TicketStatus; reply: string; note: string } = { status: 'NEW', reply: '', note: '' };

  constructor(
    private crud: CrudService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {}

  get dirty(): boolean {
    return !!this.open && (this.form.status !== this.open.status || !!this.form.reply.trim() || !!this.form.note.trim());
  }

  /** A ticket that was taken on cannot be new again. */
  get choices(): readonly TicketStatus[] {
    return this.open?.status === 'NEW' ? TICKET_STATUSES : TICKET_STATUSES.filter(s => s !== 'NEW');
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
    this.crud.get('/v1/private/platform/support/tickets', params).subscribe(res => {
      const total = Number(res?.recordsTotal) || 0;
      const last = Math.max(1, Math.ceil(total / this.perPage));
      // a resolved ticket leaves the open ones, so the page shown can be gone
      if (!(res?.tickets || []).length && this.page > last) {
        this.load(last);
        return;
      }
      this.tickets = res?.tickets || [];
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

  tone(ticket: SupportTicket): Tone {
    return TONES[ticket.status];
  }

  /** The list has no message and no answers, so the ticket is read first. */
  read(ticket: SupportTicket) {
    this.crud.get(`/v1/private/platform/support/tickets/${ticket.id}`).subscribe(
      full => this.show(full),
      () => this.toastr.error(this.translate.instant('SUPPORT.NOT_READ')));
  }

  close() {
    this.open = null;
  }

  save() {
    if (this.saving || !this.open || !this.dirty) {
      return;
    }
    const body: any = {};
    if (this.form.status !== this.open.status) {
      body.status = this.form.status;
    }
    ['reply', 'note'].forEach(key => {
      if (this.form[key].trim()) {
        body[key] = this.form[key].trim();
      }
    });
    this.saving = true;
    this.crud.patch(`/v1/private/platform/support/tickets/${this.open.id}`, body).subscribe((saved: any) => {
      this.saving = false;
      this.toastr.success(this.translate.instant('SUPPORT.SAVED'));
      this.show(saved);
      this.load();
    }, () => {
      this.saving = false;
      this.toastr.error(this.translate.instant('SUPPORT.NOT_SAVED'));
    });
  }

  private show(ticket: SupportTicket) {
    this.open = ticket;
    this.form = { status: ticket.status, reply: '', note: '' };
  }
}
