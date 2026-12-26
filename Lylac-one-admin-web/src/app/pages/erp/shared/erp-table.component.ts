import { Component, EventEmitter, Input, Output } from '@angular/core';

import { DataColumn, RowAction } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';

export type ErpColumn = DataColumn;
export type ErpRowAction = RowAction;

const toned = (tone: Tone, values: string[]): Record<string, Tone> =>
  Object.fromEntries(values.map(v => [v, tone]));

/** The shared data table with the ERP's status colours and empty text. */
@Component({
  selector: 'ngx-erp-table',
  template: `
    <ngx-data-table [columns]="columns" [rows]="rows" [actions]="actions" [loading]="loading" [tones]="tones"
      [emptyHeading]="emptyText | translate" (action)="action.emit($event)"></ngx-data-table>
  `,
  standalone: false,
})
export class ErpTableComponent {
  @Input() columns: ErpColumn[] = [];
  @Input() rows: any[] = [];
  @Input() actions: ErpRowAction[] = [];
  @Input() loading = false;
  @Input() emptyText = 'ERP.EMPTY';
  @Output() action = new EventEmitter<{ action: string; row: any }>();

  readonly tones: Record<string, Tone> = {
    ...toned('danger', ['EXPIRED', 'FAILED', 'RECALLED', 'CANCELLED']),
    ...toned('pending', ['NEAR_EXPIRY', 'QUARANTINED', 'PENDING_APPROVAL', 'PENDING']),
    ...toned('success', ['ACTIVE', 'POSTED', 'PAID', 'DONE', 'OPEN']),
  };
}
