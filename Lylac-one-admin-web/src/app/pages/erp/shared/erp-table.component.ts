import { Component, EventEmitter, Input, Output } from '@angular/core';

import { PagedList } from '../../shared/utils/paged-list';

import { DataColumn, RowAction } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';

export type ErpColumn = DataColumn;
export type ErpRowAction = RowAction;

const toned = (tone: Tone, values: string[]): Record<string, Tone> =>
  Object.fromEntries(values.map(v => [v, tone]));

/**
 * The shared data table with the ERP's status colours and empty text. Given a `list`, it shows that
 * list's page, total, sort and load failure, and pages, sorts and resizes it (ADR 0050).
 */
@Component({
  selector: 'ngx-erp-table',
  template: `
    <ngx-data-table *ngIf="list; else plain" [columns]="columns" [rows]="list.rows" [actions]="actions"
      [loading]="list.loading" [failed]="list.failed" [tones]="tones"
      [emptyHeading]="(list.filtered ? 'ERP.NO_MATCH' : emptyText) | translate"
      [page]="list.query.page" [perPage]="list.query.size" [total]="list.total"
      [sort]="list.query.sort" [direction]="list.query.direction" [pageSizes]="list.sizes"
      [stickyActions]="stickyActions"
      (pageChange)="list.setPage($event)" (sortChange)="list.setSort($event)" (perPageChange)="list.setSize($event)"
      (retry)="list.load()" (action)="action.emit($event)"></ngx-data-table>
    <ng-template #plain>
      <ngx-data-table [columns]="columns" [rows]="rows" [actions]="actions" [loading]="loading" [tones]="tones"
        [stickyActions]="stickyActions"
        [emptyHeading]="emptyText | translate" (action)="action.emit($event)"></ngx-data-table>
    </ng-template>
  `,
  standalone: false,
})
export class ErpTableComponent {
  @Input() columns: ErpColumn[] = [];
  @Input() rows: any[] = [];
  @Input() actions: ErpRowAction[] = [];
  @Input() loading = false;
  /** Keeps the row buttons in sight while a wide table scrolls. */
  @Input() stickyActions = false;
  @Input() emptyText = 'ERP.EMPTY';
  /** A list paged by the API; when set, `rows` and `loading` are not used. */
  @Input() list: PagedList | null = null;
  @Output() action = new EventEmitter<{ action: string; row: any }>();

  readonly tones: Record<string, Tone> = {
    ...toned('danger', ['EXPIRED', 'FAILED', 'RECALLED', 'CANCELLED']),
    ...toned('pending', ['NEAR_EXPIRY', 'QUARANTINED', 'PENDING_APPROVAL', 'PENDING']),
    ...toned('success', ['ACTIVE', 'POSTED', 'PAID', 'DONE', 'OPEN']),
  };
}
