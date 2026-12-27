import {
  Component, ContentChildren, EventEmitter, Input, OnChanges, Output, QueryList, TemplateRef,
} from '@angular/core';
import { Router } from '@angular/router';

import { asList } from '../../utils/as-list';
import { Tone } from '../status-badge/status-badge.component';
import { CellDirective } from './cell.directive';

export interface DataColumn {
  key: string;
  /** Translation key of the column title. */
  title: string;
  type?: 'text' | 'number' | 'money' | 'date' | 'datetime' | 'badge' | 'bool';
}

export interface RowAction {
  id: string;
  /** Translation key of the button label. */
  label: string;
  /** Shows the button only for rows where this returns true. */
  when?: (row: any) => boolean;
}

/**
 * A list as a table, and as one card per row on phones. Sorting, paging and filtering happen on the
 * server. A row opens with `rowLink` (a page) or `rowClick` (a drawer): the first column then holds
 * a real link or button, so it also works from the keyboard.
 */
@Component({
  selector: 'ngx-data-table',
  templateUrl: './data-table.component.html',
  styleUrls: ['./data-table.component.scss'],
  standalone: false,
})
export class DataTableComponent implements OnChanges {
  @Input() columns: DataColumn[] = [];
  @Input() rows: any[] = [];
  @Input() actions: RowAction[] = [];
  @Input() loading = false;
  @Input() failed = false;
  /** Already translated. */
  @Input() emptyHeading: string;
  @Input() emptyText: string;
  /** Colour of a `badge` column's values. */
  @Input() tones: Record<string, Tone> = {};
  @Input() rowLink: (row: any) => any[];
  /** Query parameters of the row links. */
  @Input() rowParams: Record<string, any> | null;
  @Input() page = 1;
  @Input() perPage = 20;
  /** Number of rows on all pages; without it there is no pager. */
  @Input() total: number;

  @Output() action = new EventEmitter<{ action: string; row: any }>();
  @Output() rowClick = new EventEmitter<any>();
  @Output() pageChange = new EventEmitter<number>();
  @Output() retry = new EventEmitter<void>();

  @ContentChildren(CellDirective) cells: QueryList<CellDirective>;

  constructor(private router: Router) { }

  get opens(): boolean {
    return !!this.rowLink || this.rowClick.observed;
  }

  get pages(): number {
    return Math.max(1, Math.ceil((this.total || 0) / this.perPage));
  }

  get from(): number {
    return (this.page - 1) * this.perPage + 1;
  }

  get to(): number {
    return Math.min(this.page * this.perPage, this.total);
  }

  ngOnChanges() {
    this.rows = asList(this.rows);
  }

  template(key: string): TemplateRef<any> | undefined {
    return this.cells?.find(c => c.ngxCell === key)?.template;
  }

  value(row: any, key: string): any {
    return key.split('.').reduce((v, k) => (v == null ? v : v[k]), row);
  }

  /** A totals row puts its label under a date column; the date pipe throws on anything but a date. */
  isDate(value: unknown): boolean {
    return typeof value !== 'string' || !isNaN(Date.parse(value));
  }

  isNumeric(column: DataColumn): boolean {
    return column.type === 'number' || column.type === 'money';
  }

  visibleActions(row: any): RowAction[] {
    return asList<RowAction>(this.actions).filter(a => !a.when || a.when(row));
  }

  /** A click anywhere on the row, unless it was meant for a control or selects text. */
  onRow(event: MouseEvent, row: any) {
    const inControl = (event.target as HTMLElement).closest('a, button, input, select, label, nb-toggle, nb-checkbox');
    if (!this.opens || inControl || window.getSelection()?.toString()) {
      return;
    }
    this.open(row);
  }

  open(row: any) {
    if (this.rowLink) {
      this.router.navigate(this.rowLink(row), { queryParams: this.rowParams });
    } else {
      this.rowClick.emit(row);
    }
  }
}
