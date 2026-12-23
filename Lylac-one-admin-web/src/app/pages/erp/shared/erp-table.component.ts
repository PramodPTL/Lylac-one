import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';

import { asList } from '../../shared/utils/as-list';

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
export class ErpTableComponent implements OnChanges {
  @Input() columns: ErpColumn[] = [];
  @Input() rows: any[] = [];
  @Input() actions: ErpRowAction[] = [];
  @Input() loading = false;
  @Input() emptyText = 'ERP.EMPTY';
  @Output() action = new EventEmitter<{ action: string; row: any }>();

  ngOnChanges() {
    this.rows = asList(this.rows);
  }

  value(row: any, key: string): any {
    return key.split('.').reduce((v, k) => (v == null ? v : v[k]), row);
  }

  /** A totals row puts its label under a date column; the date pipe throws on anything but a date. */
  isDate(value: unknown): boolean {
    return typeof value !== 'string' || !isNaN(Date.parse(value));
  }

  visibleActions(row: any): ErpRowAction[] {
    return this.actions.filter(a => !a.when || a.when(row));
  }
}
