import { Component, EventEmitter, Input, Output } from '@angular/core';

export interface ErpColumn {
  key: string;
  /** Translation key of the column title. */
  title: string;
  type?: 'text' | 'number' | 'money' | 'date' | 'datetime' | 'badge' | 'bool';
}

export interface ErpRowAction {
  id: string;
  /** Translation key of the button label. */
  label: string;
  /** Shows the button only for rows where this returns true. */
  when?: (row: any) => boolean;
}

/**
 * Dense read-only grid for ERP lists (many numeric columns, right-aligned money). Kept simple on
 * purpose: sorting, paging and filtering happen on the server.
 */
@Component({
  selector: 'ngx-erp-table',
  templateUrl: './erp-table.component.html',
  styleUrls: ['./erp-table.component.scss'],
  standalone: false,
})
export class ErpTableComponent {
  @Input() columns: ErpColumn[] = [];
  @Input() rows: any[] = [];
  @Input() actions: ErpRowAction[] = [];
  @Input() loading = false;
  @Input() emptyText = 'ERP.EMPTY';
  @Output() action = new EventEmitter<{ action: string; row: any }>();

  value(row: any, key: string): any {
    return key.split('.').reduce((v, k) => (v == null ? v : v[k]), row);
  }

  visibleActions(row: any): ErpRowAction[] {
    return this.actions.filter(a => !a.when || a.when(row));
  }
}
