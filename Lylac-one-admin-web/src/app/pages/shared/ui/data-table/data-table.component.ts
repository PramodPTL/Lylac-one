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
  /** Shows the Yes of a `bool` column as a badge in this colour. */
  yesTone?: Tone;
  /** The API's sort key for this column; with it the title is a button that sorts the list (ADR 0050). */
  sort?: string;
}

export interface SortState {
  sort: string | null;
  direction: 'asc' | 'desc' | null;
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
 * server: a column with a `sort` key has a sort button in its title, and the pager offers the first,
 * previous, next and last pages and, with `pageSizes`, the page size (ADR 0050). A row opens with
 * `rowLink` (a page) or `rowClick` (a drawer): the first column then holds a real link or button, so
 * it also works from the keyboard.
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
  /** Keeps the buttons in sight at the right edge while a wide table scrolls under them. */
  @Input() stickyActions = false;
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
  /** The column the list is sorted by, as an API sort key, and its direction. */
  @Input() sort: string | null = null;
  @Input() direction: 'asc' | 'desc' | null = null;
  /** Page sizes to choose from; without them the size is fixed. */
  @Input() pageSizes: number[] = [];

  @Output() action = new EventEmitter<{ action: string; row: any }>();
  @Output() rowClick = new EventEmitter<any>();
  @Output() pageChange = new EventEmitter<number>();
  /** A sortable column's title was clicked: its key, and the direction it should now take. */
  @Output() sortChange = new EventEmitter<SortState>();
  @Output() perPageChange = new EventEmitter<number>();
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

  /** The pager shows when there is more than one page, or a page size to choose. */
  get paged(): boolean {
    return this.total > 0 && (this.total > this.perPage || this.pageSizes?.length > 0);
  }

  ariaSort(column: DataColumn): 'ascending' | 'descending' | 'none' | null {
    if (!column.sort) {
      return null;
    }
    if (column.sort !== this.sort) {
      return 'none';
    }
    return this.direction === 'desc' ? 'descending' : 'ascending';
  }

  /** The same column flips its direction; another starts ascending. */
  toggleSort(column: DataColumn) {
    if (!column.sort || this.loading) {
      return;
    }
    const direction = column.sort === this.sort && this.direction !== 'desc' ? 'desc' : 'asc';
    this.sortChange.emit({ sort: column.sort, direction });
  }

  changeSize(value: string) {
    const size = Number(value);
    if (size && size !== this.perPage) {
      this.perPageChange.emit(size);
    }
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
