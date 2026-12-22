import { Component, Input, OnChanges } from '@angular/core';

export interface ErpChartPoint {
  /** Short text under or beside the bar. */
  label: string;
  value: number;
  /** Heading of the hover card; the label when absent. */
  title?: string;
  /** Extra lines of the hover card and columns of the table view. */
  details?: { label: string; value: string }[];
}

export const formatErpAmount = (value: number, money: boolean): string =>
  (money ? '₹' : '') + Number(value).toLocaleString('en-IN', money
    ? { minimumFractionDigits: 2, maximumFractionDigits: 2 }
    : { maximumFractionDigits: 3 });

/** The next 1, 2 or 5 times a power of ten, so the axis ends on a round figure. */
const niceCeil = (value: number): number => {
  if (value <= 0) {
    return 0;
  }
  const power = Math.pow(10, Math.floor(Math.log10(value)));
  return [1, 2, 5, 10].find(step => step * power >= value) * power;
};

/**
 * One-series bar chart without a chart library: upright columns for a time series, or ranked rows.
 * Each bar shows its figures on hover or focus, and the same data can be read as a table.
 */
@Component({
  selector: 'ngx-erp-chart',
  templateUrl: './erp-chart.component.html',
  styleUrls: ['./erp-chart.component.scss'],
  standalone: false,
})
export class ErpChartComponent implements OnChanges {
  @Input() type: 'columns' | 'rows' = 'columns';
  @Input() points: ErpChartPoint[] = [];
  @Input() money = true;
  /** Translation keys of the label and value headings of the table view. */
  @Input() labelTitle = '';
  @Input() valueTitle = '';

  table = false;
  active: number = null;
  top = 0;
  bottom = 0;
  ticks: number[] = [];
  labelEvery = 1;

  ngOnChanges() {
    const values = this.points.map(p => p.value);
    this.top = niceCeil(Math.max(0, ...values));
    this.bottom = -niceCeil(Math.max(0, ...values.map(v => -v)));
    if (!this.top && !this.bottom) {
      this.top = 1;
    }
    const middle = (this.top + this.bottom) / 2;
    this.ticks = this.bottom ? [this.top, 0, this.bottom] : [this.top, middle, 0];
    this.labelEvery = Math.max(1, Math.ceil(this.points.length / 8));
    this.active = null;
  }

  format(value: number): string {
    return formatErpAmount(value, this.money);
  }

  /** Distance of a value from the bottom of the plot, in percent. */
  position(value: number): number {
    return (value - this.bottom) / (this.top - this.bottom) * 100;
  }

  height(value: number): number {
    return Math.abs(value) / (this.top - this.bottom) * 100;
  }

  width(value: number): number {
    return Math.max(0, value) / (this.top || 1) * 100;
  }

  /** The hover card opens towards the middle of the plot, so it stays inside the card. */
  tipShift(index: number): number {
    return this.points.length > 1 ? index / (this.points.length - 1) * 100 : 50;
  }
}
