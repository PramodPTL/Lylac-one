import { Component, OnDestroy, OnInit } from '@angular/core';
import { Subscription } from 'rxjs';

import { DataColumn } from '../../../shared/ui/data-table/data-table.component';
import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';

const LATE = ['days1to30', 'days31to60', 'days61to90', 'over90'];

/** The sum of some amounts, added in paise so that no rounding shows. */
const sum = (amounts: any[]): number => amounts.reduce((s, a) => s + Math.round((Number(a) || 0) * 100), 0) / 100;

interface Side {
  type: 'CUSTOMER' | 'SUPPLIER';
  heading: string;
  empty: string;
  columns: DataColumn[];
  rows: any[];
  total: number;
  overdue: number;
  loading: boolean;
  failed: boolean;
  reading?: Subscription;
}

/**
 * Who owes what (plan V7.2): the customers who owe the pharmacy, and apart from them the suppliers the
 * pharmacy owes, each with its total and what is past its due date. Whoever is overdue comes first.
 */
@Component({
  selector: 'ngx-erp-ageing',
  templateUrl: './erp-ageing.component.html',
  styleUrls: ['./erp-ageing.component.scss'],
  standalone: false,
})
export class ErpAgeingComponent implements OnInit, OnDestroy {
  readonly late = LATE;
  readonly sides: Side[] = [
    this.side('CUSTOMER', 'ERP.MON.CUSTOMERS_OWE', 'ERP.MON.CUSTOMERS_OWE_NONE', 'ERP.SAL.CUSTOMER'),
    this.side('SUPPLIER', 'ERP.MON.WE_OWE', 'ERP.MON.WE_OWE_NONE', 'ERP.COL.SUPPLIER'),
  ];

  constructor(private erp: ErpService) { }

  ngOnInit() {
    this.sides.forEach(s => this.load(s));
  }

  ngOnDestroy() {
    this.sides.forEach(s => s.reading?.unsubscribe());
  }

  load(side: Side) {
    side.loading = true;
    side.failed = false;
    side.reading?.unsubscribe();
    side.reading = this.erp.getQuietly('/payments/ageing', { partyType: side.type }).subscribe(answer => {
      side.rows = asList<any>(answer).map(r => ({ ...r, overdue: sum(LATE.map(k => r[k])) }))
        .sort((a, b) => b.overdue - a.overdue || b.total - a.total);
      side.total = sum(side.rows.map(r => r.total));
      side.overdue = sum(side.rows.map(r => r.overdue));
      side.loading = false;
    }, () => {
      side.rows = [];
      side.loading = false;
      side.failed = true;
    });
  }

  private side(type: Side['type'], heading: string, empty: string, party: string): Side {
    return {
      type, heading, empty, rows: [], total: 0, overdue: 0, loading: false, failed: false,
      columns: [
        { key: 'partyName', title: party },
        { key: 'notDue', title: 'ERP.MON.NOT_DUE', type: 'money' },
        { key: 'days1to30', title: 'ERP.MON.LATE_1_30', type: 'money' },
        { key: 'days31to60', title: 'ERP.MON.LATE_31_60', type: 'money' },
        { key: 'days61to90', title: 'ERP.MON.LATE_61_90', type: 'money' },
        { key: 'over90', title: 'ERP.MON.LATE_90', type: 'money' },
        { key: 'overdue', title: 'ERP.MON.OVERDUE', type: 'money' },
        { key: 'total', title: 'ERP.ACC.TOTAL', type: 'money' },
      ],
    };
  }
}
