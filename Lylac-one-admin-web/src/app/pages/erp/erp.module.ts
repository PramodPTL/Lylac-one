import { NgModule } from '@angular/core';

import { SharedModule } from '../shared/shared.module';
import { ErpRoutingModule } from './erp-routing.module';
import { ErpComponent } from './erp.component';
import { ErpTableComponent } from './shared/erp-table.component';
import { ErpChartComponent } from './shared/erp-chart.component';
import { ErpDashboardComponent } from './dashboard/erp-dashboard.component';
import { ErpSettingsComponent } from './settings/erp-settings.component';
import { ErpEmployeesComponent } from './employees/erp-employees.component';
import { ErpAuditComponent } from './audit/erp-audit.component';
import { ErpInventoryComponent } from './inventory/erp-inventory.component';
import { ErpCountsComponent } from './counts/erp-counts.component';
import { ErpCatalogComponent } from './catalog/erp-catalog.component';
import { ErpAccountingComponent } from './accounting/erp-accounting.component';
import { ErpGstComponent } from './gst/erp-gst.component';
import { ErpPurchasingComponent } from './purchasing/erp-purchasing.component';
import { ErpSalesComponent } from './sales/erp-sales.component';
import { ErpDocumentsComponent } from './documents/erp-documents.component';
import { ErpImportsComponent } from './imports/erp-imports.component';
import { ErpReportsComponent } from './reports/erp-reports.component';
import { ErpPlatformComponent } from './platform/erp-platform.component';
import { ErpPlatformOverviewComponent } from './platform/erp-platform-overview.component';
import { ErpMoneyComponent } from './money/erp-money.component';

/** v2 ERP workspace (docs/v2, plan V1.11): one lazy-loaded area, one route per module screen. */
@NgModule({
  declarations: [
    ErpComponent,
    ErpTableComponent,
    ErpChartComponent,
    ErpDashboardComponent,
    ErpSettingsComponent,
    ErpEmployeesComponent,
    ErpAuditComponent,
    ErpCatalogComponent,
    ErpInventoryComponent,
    ErpCountsComponent,
    ErpAccountingComponent,
    ErpGstComponent,
    ErpPurchasingComponent,
    ErpSalesComponent,
    ErpMoneyComponent,
    ErpDocumentsComponent,
    ErpImportsComponent,
    ErpReportsComponent,
    ErpPlatformComponent,
    ErpPlatformOverviewComponent,
  ],
  imports: [
    ErpRoutingModule,
    SharedModule,
  ],
})
export class ErpModule { }
