import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';
import { map } from 'rxjs/operators';

import { ErpService } from '../services/erp.service';
import {
  ColumnMatch, FileField, inOurColumns, isMatched, matchFor, rememberColumns,
} from '../shared/file-import/columns';
import { readSheet, SheetError, toCsv } from '../shared/file-import/spreadsheet';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { FilterDate, FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { AddressList } from '../../shared/utils/address-list';
import { languageOf, Memo } from '../../shared/utils/memo';

/** What the API takes in one file. */
const MAX_ROWS = 5000;
const MAX_BYTES = 2 * 1024 * 1024;

/**
 * Data import: choose a CSV or Excel file, match its columns to ours, check it, read its errors, then bring it in
 * (plan V9.5). The place in the list of
 * earlier files is in the address (ADR 0052).
 */
@Component({
  selector: 'ngx-erp-imports',
  templateUrl: './erp-imports.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpImportsComponent implements OnInit, OnDestroy {
  kinds = ['PRODUCTS', 'OPENING_STOCK', 'CUSTOMERS', 'SUPPLIERS', 'OPENING_BALANCES'];
  kind = 'PRODUCTS';
  fileName = '';
  reading = false;
  failure = '';
  fields: FileField[] = [];
  header: string[] = [];
  rows: string[][] = [];
  match: ColumnMatch = {};
  result: any = null;
  readonly statuses = ['VALID', 'INVALID', 'COMMITTED'];
  readonly history = new AddressList(p => this.erp.getPage('/imports', p).pipe(
    map(page => ({ ...page, items: page.items.map(f => ({ ...f, kindName: this.kindName(f.kind),
      statusName: this.statusName(f.status) })) }))),
  this.router, this.route, {
    sort: 'date', direction: 'desc', sorts: ['date', 'name', 'status'], filters: ['q', 'kind', 'status', 'from', 'to'],
  });

  columns: ErpColumn[] = [
    { key: 'createdAt', title: 'ERP.COL.WHEN', type: 'datetime', sort: 'date' },
    { key: 'kindName', title: 'ERP.COL.TYPE' },
    { key: 'fileName', title: 'ERP.COL.FILE', sort: 'name' },
    { key: 'rowCount', title: 'ERP.IMP.ROWS', type: 'number' },
    { key: 'errorCount', title: 'ERP.IMP.ERRORS', type: 'number' },
    { key: 'statusName', title: 'ERP.COL.STATUS', type: 'badge', sort: 'status' },
    { key: 'result', title: 'ERP.IMP.RESULT' },
  ];
  actions: ErpRowAction[] = [
    { id: 'open', label: 'ERP.DOC.DETAILS' },
    { id: 'errors', label: 'ERP.IMP.ERROR_REPORT', when: r => r.errorCount > 0 },
  ];
  errorColumns: ErpColumn[] = [
    { key: 'row', title: 'ERP.IMP.ROW', type: 'number' },
    { key: 'column', title: 'ERP.IMP.COLUMN' },
    { key: 'message', title: 'ERP.IMP.PROBLEM' },
  ];

  private readonly memo = new Memo();
  private readonly subs = new Subscription();

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
              private router: Router, private route: ActivatedRoute) { }

  get selects(): FilterSelect[] {
    return this.memo.get('selects', [...languageOf(this.translate)], () => [
      { key: 'kind', label: this.translate.instant('ERP.COL.TYPE'), all: this.translate.instant('ERP.ALL_TYPES'),
        options: this.kinds.map(k => ({ value: k, label: this.kindName(k) })) },
      { key: 'status', label: this.translate.instant('ERP.COL.STATUS'), all: this.translate.instant('ERP.ALL_STATUSES'),
        options: this.statuses.map(s => ({ value: s, label: this.statusName(s) })) },
    ]);
  }

  get dates(): FilterDate[] {
    return this.memo.get('dates', [...languageOf(this.translate)], () => [
      { key: 'from', label: this.translate.instant('UI.DATE_FROM') },
      { key: 'to', label: this.translate.instant('UI.DATE_TO') },
    ]);
  }

  get ready(): boolean {
    return this.header.length > 0 && this.fields.length > 0 && isMatched(this.fields, this.match);
  }

  ngOnInit() {
    this.chooseKind(this.kind);
    this.subs.add(this.route.queryParamMap.subscribe(address => this.history.read(address)));
    // the names of kinds and statuses are put in when the page is read
    this.subs.add(this.translate.onLangChange.subscribe(() => this.history.load()));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
    this.history.close();
  }

  /** The template with a tablet, a syrup and a tin filled in (units plan, phase 5). */
  sample() {
    this.erp.blob(`/imports/samples/${this.kind}`).subscribe(b => this.erp.open(b, this.kind.toLowerCase() + '-sample.csv'));
  }

  template() {
    this.erp.blob(`/imports/templates/${this.kind}`).subscribe(b => this.erp.open(b, this.kind.toLowerCase() + '-template.csv'));
  }

  pick(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    if (!file) {
      return;
    }
    this.fileName = file.name;
    this.header = [];
    this.failure = '';
    this.result = null;
    this.reading = true;
    readSheet(file).then(rows => this.openFile(rows), e =>
      this.failure = this.translate.instant('ERP.FILE.' + (e instanceof SheetError ? e.code : 'UNREADABLE')))
      .finally(() => this.reading = false);
    input.value = '';
  }

  /** Reads which columns this kind of file has, and matches the chosen file to them. */
  chooseKind(kind: string) {
    this.kind = kind;
    this.fields = [];
    this.erp.get(`/imports/templates/${kind}/columns`).subscribe(c => {
      if (kind === this.kind) {
        this.fields = c.columns.map((key: string) => ({ key, required: c.required.includes(key) }));
        this.match = matchFor(kind, this.header, this.fields);
      }
    });
  }

  openFile([header, ...rows]: string[][]) {
    if (!rows.length) {
      this.failure = this.translate.instant('ERP.FILE.EMPTY');
      return;
    }
    this.header = header;
    this.rows = rows;
    this.match = matchFor(this.kind, header, this.fields);
  }

  /** Sends the file in our own columns. */
  check() {
    const content = toCsv(inOurColumns(this.rows, this.fields, this.match));
    if (this.rows.length > MAX_ROWS || new Blob([content]).size > MAX_BYTES) {
      this.failure = this.translate.instant('ERP.FILE.TOO_BIG', { rows: MAX_ROWS.toLocaleString('en-IN'), size: 2 });
      return;
    }
    this.failure = '';
    rememberColumns(this.kind, this.header, this.match);
    this.erp.post('/imports', { kind: this.kind, fileName: this.fileName, content }).subscribe(r => {
      this.result = r;
      this.history.load();
    });
  }

  commit() {
    this.erp.post(`/imports/${this.result.id}/commit`, {}).subscribe(r => {
      this.result = { ...this.result, ...r, errors: [] };
      this.toastr.success(r.result);
      this.history.load();
    });
  }

  onAction(e: { action: string; row: any }) {
    if (e.action === 'errors') {
      this.erp.blob(`/imports/${e.row.id}/errors.csv`)
        .subscribe(b => this.erp.open(b, `import-${e.row.id}-errors.csv`));
    } else {
      this.erp.get(`/imports/${e.row.id}`).subscribe(r => this.result = r);
    }
  }

  private kindName(kind: string): string {
    return this.translate.instant('ERP.IMP.KINDS.' + kind);
  }

  private statusName(status: string): string {
    return this.translate.instant('ERP.IMP.STATUSES.' + status);
  }
}
