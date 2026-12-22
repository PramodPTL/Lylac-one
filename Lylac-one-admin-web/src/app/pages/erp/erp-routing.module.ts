import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';

import { ErpComponent } from './erp.component';
import { ErpDashboardComponent } from './dashboard/erp-dashboard.component';
import { ErpSettingsComponent } from './settings/erp-settings.component';
import { ErpEmployeesComponent } from './employees/erp-employees.component';
import { ErpAuditComponent } from './audit/erp-audit.component';

const routes: Routes = [{
  path: '',
  component: ErpComponent,
  children: [
    { path: 'dashboard', component: ErpDashboardComponent },
    { path: 'settings', component: ErpSettingsComponent },
    { path: 'employees', component: ErpEmployeesComponent },
    { path: 'audit', component: ErpAuditComponent },
    { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  ],
}];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class ErpRoutingModule { }
