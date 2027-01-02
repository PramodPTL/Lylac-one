import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';

import { ErpComponent } from './erp.component';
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
import { ErpMoneyComponent } from './money/erp-money.component';
import { ErpDocumentsComponent } from './documents/erp-documents.component';
import { ErpImportsComponent } from './imports/erp-imports.component';
import { ErpReportsComponent } from './reports/erp-reports.component';
import { ErpPlatformComponent } from './platform/erp-platform.component';
import { ErpPlatformMedicinesComponent } from './platform/medicines/erp-platform-medicines.component';
import { ErpAccessGuard } from './erp-access.guard';
import { RoleGuard } from '../shared/guards/role.guard';

const routes: Routes = [{
  // the overview is the platform admin's start page; old links still work
  path: 'platform/overview',
  redirectTo: '/pages/home',
}, {
  // Lylac-One's shared medicine list (docs/v2/medicine-list-plan.md)
  path: 'platform/medicines',
  component: ErpPlatformMedicinesComponent,
  canActivate: [RoleGuard],
  data: { only: ['isSuperadmin'] },
}, {
  // platform users (SUPERADMIN) work outside the pharmacy shell, which needs a pharmacy context
  path: 'platform',
  component: ErpPlatformComponent,
  canActivate: [RoleGuard],
  data: { only: ['isSuperadmin'] },
}, {
  path: '',
  component: ErpComponent,
  canActivateChild: [ErpAccessGuard],
  children: [
    { path: 'dashboard', component: ErpDashboardComponent },
    { path: 'settings', component: ErpSettingsComponent },
    { path: 'employees', component: ErpEmployeesComponent },
    { path: 'audit', component: ErpAuditComponent },
    { path: 'products', component: ErpCatalogComponent },
    { path: 'inventory', component: ErpInventoryComponent },
    { path: 'counts', component: ErpCountsComponent },
    { path: 'accounting', component: ErpAccountingComponent },
    { path: 'gst', component: ErpGstComponent },
    { path: 'purchasing', component: ErpPurchasingComponent },
    { path: 'sales', component: ErpSalesComponent },
    { path: 'money', component: ErpMoneyComponent },
    { path: 'documents', component: ErpDocumentsComponent },
    { path: 'imports', component: ErpImportsComponent },
    { path: 'reports', component: ErpReportsComponent },
    { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  ],
}];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class ErpRoutingModule { }
