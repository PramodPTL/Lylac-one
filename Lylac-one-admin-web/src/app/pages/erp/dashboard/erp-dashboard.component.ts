import { Component, OnDestroy, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { of, Subscription } from 'rxjs';
import { catchError } from 'rxjs/operators';

import { ErpContext, ErpService } from '../services/erp.service';
import { ErpChartPoint, formatErpAmount } from '../shared/erp-chart.component';
import { ErpColumn } from '../shared/erp-table.component';

interface ErpDashboardChart {
  report: string;
  title: string;
  hint: string;
  labelTitle: string;
  valueTitle: string;
  type: 'columns' | 'rows';
  /** Follows the chosen number of days. */
  dated: boolean;
  points: ErpChartPoint[];
  total: number;
  loading: boolean;
  failed: boolean;
}

/* eslint-disable @typescript-eslint/naming-convention -- the keys are the server's widget keys */
/** Where a figure's tile leads. A tile only exists when the user may see its figure. */
const WIDGET_LINKS: { [key: string]: { path: string; icon: string } } = {
  SALES_TODAY: { path: 'sales', icon: 'shopping-cart-outline' },
  SALES_MONTH: { path: 'sales', icon: 'trending-up-outline' },
  STOCK_VALUE: { path: 'inventory', icon: 'cube-outline' },
  LOW_STOCK: { path: 'inventory', icon: 'alert-triangle-outline' },
  RECEIVABLES: { path: 'money', icon: 'people-outline' },
  PAYABLES: { path: 'money', icon: 'car-outline' },
  EMPLOYEES: { path: 'employees', icon: 'person-outline' },
};
/* eslint-enable @typescript-eslint/naming-convention */

const BARS = 8;

const isoDay = (d: Date): string =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** ERP home: activation for a new business, then today's figures, graphs and branches (plan V1.11, V10.4). */
@Component({
  selector: 'ngx-erp-dashboard',
  templateUrl: './erp-dashboard.component.html',
  styleUrls: ['../erp-page.scss', './erp-dashboard.component.scss'],
  standalone: false,
})
export class ErpDashboardComponent implements OnInit, OnDestroy {
  context: ErpContext;
  dashboard: any;
  activating = false;
  days = 30;
  charts: ErpDashboardChart[] = [];
  readonly ranges = [7, 30, 90];
  readonly links = WIDGET_LINKS;

  branchColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'head', title: 'ERP.COL.HEAD_BRANCH', type: 'bool' },
    { key: 'stateCode', title: 'ERP.COL.STATE' },
    { key: 'reservationTimeoutHours', title: 'ERP.COL.RESERVATION_HOURS', type: 'number' },
  ];

  private contextSub: Subscription;
  private dataSubs = new Subscription();
  private chartSubs = new Subscription();

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.contextSub = this.erp.context$.subscribe(c => {
      this.context = c;
      this.load();
    });
  }

  ngOnDestroy() {
    this.contextSub?.unsubscribe();
    this.dataSubs.unsubscribe();
    this.chartSubs.unsubscribe();
  }

  setDays(days: number) {
    this.days = days;
    this.loadCharts();
  }

  value(widget: any): string {
    return formatErpAmount(widget.value, widget.money);
  }

  activate() {
    this.activating = true;
    this.erp.activate().subscribe({
      next: () => {
        this.activating = false;
        this.toastr.success(this.translate.instant('ERP.ACTIVATED'));
        this.erp.loadContext().subscribe();
      },
      error: () => this.activating = false,
    });
  }

  private load() {
    this.dataSubs.unsubscribe();
    this.dataSubs = new Subscription();
    this.chartSubs.unsubscribe();
    this.charts = [];
    if (!this.context?.activated) {
      return;
    }
    if (this.erp.can('dashboard.view')) {
      this.dataSubs.add(this.erp.get('/dashboard')
        .subscribe({ next: d => this.dashboard = d, error: () => this.dashboard = null }));
    }
    if (this.erp.hasFeature('reports') && this.erp.can('reports.view')) {
      // the server lists the reports this user and plan allow; a graph shows only for those
      this.dataSubs.add(this.erp.get('/reports').pipe(catchError(() => of([]))).subscribe((allowed: any[]) => {
        const keys = allowed.map(d => d.key);
        this.charts = this.allCharts().filter(c => keys.includes(c.report));
        this.loadCharts();
      }));
    }
  }

  private allCharts(): ErpDashboardChart[] {
    const chart = (report: string, name: string, type: 'columns' | 'rows', dated: boolean,
      labelTitle: string, valueTitle: string): ErpDashboardChart => ({
      report, type, dated, labelTitle, valueTitle, title: `ERP.DASH.${name}`, hint: `ERP.DASH.${name}_HINT`,
      points: [], total: 0, loading: true, failed: false,
    });
    return [
      chart('SALES_BY_DAY', 'SALES_TREND', 'columns', true, 'ERP.DASH.DATE', 'ERP.DASH.NET_SALES'),
      chart('SALES_BY_PRODUCT', 'TOP_PRODUCTS', 'rows', true, 'ERP.DASH.PRODUCT', 'ERP.DASH.NET_SALES'),
      chart('PURCHASES_BY_SUPPLIER', 'PURCHASES', 'rows', true, 'ERP.DASH.SUPPLIER', 'ERP.DASH.NET_PURCHASES'),
      chart('CURRENT_STOCK', 'STOCK', 'rows', false, 'ERP.DASH.PRODUCT', 'ERP.DASH.STOCK_AT_COST'),
    ];
  }

  private loadCharts() {
    this.chartSubs.unsubscribe();
    this.chartSubs = new Subscription();
    const today = new Date();
    const from = new Date(today.getFullYear(), today.getMonth(), today.getDate() - this.days + 1);
    this.charts.forEach(chart => {
      chart.loading = true;
      chart.failed = false;
      const params = chart.dated ? { from: isoDay(from), to: isoDay(today) } : {};
      this.chartSubs.add(this.erp.get(`/reports/${chart.report}`, params).subscribe({
        next: r => {
          chart.points = chart.report === 'SALES_BY_DAY' ? this.byDay(r.rows, from) : this.ranked(chart.report, r.rows);
          chart.total = Number(chart.report === 'SALES_BY_DAY' ? r.totals.net : 0);
          chart.loading = false;
        },
        error: () => {
          chart.loading = false;
          chart.failed = true;
        },
      }));
    });
  }

  /** One column for every day of the range; the report leaves out days with no sales or returns. */
  private byDay(rows: any[], from: Date): ErpChartPoint[] {
    if (!rows.length) {
      return [];
    }
    const found = new Map<string, any>(rows.map(r =>
      [String(r.day).length === 10 ? r.day : isoDay(new Date(r.day)), r]));
    return Array.from({ length: this.days }, (_, i) => {
      const day = new Date(from.getFullYear(), from.getMonth(), from.getDate() + i);
      const row = found.get(isoDay(day)) || {};
      const label = day.toLocaleDateString('en-IN', { day: 'numeric', month: 'short' });
      return {
        label,
        title: day.toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' }),
        value: Number(row.net || 0),
        details: [
          this.detail('INVOICES', row.invoices, false),
          this.detail('BILLED', row.total, true),
          this.detail('CREDITED', row.return_total, true),
        ],
      };
    });
  }

  /** The largest rows of a report, biggest first. */
  private ranked(report: string, rows: any[]): ErpChartPoint[] {
    const [key, details]: [string, [string, string, boolean][]] = report === 'SALES_BY_PRODUCT'
      ? ['net_taxable', [['SOLD', 'sold', false], ['MARGIN', 'margin', true]]]
      : report === 'PURCHASES_BY_SUPPLIER'
        ? ['net', [['BILLS', 'bills', false], ['RETURNED', 'returned', true]]]
        : ['value', [['AVAILABLE', 'available', false], ['BATCHES', 'batches', false]]];
    return rows.filter(r => Number(r[key]) > 0)
      .sort((a, b) => Number(b[key]) - Number(a[key]))
      .slice(0, BARS)
      .map(r => ({
        label: r.name || r.sku,
        value: Number(r[key]),
        details: details.map(([name, field, money]) => this.detail(name, r[field], money)),
      }));
  }

  private detail(name: string, value: any, money: boolean) {
    return { label: this.translate.instant(`ERP.DASH.${name}`), value: formatErpAmount(value || 0, money) };
  }
}
