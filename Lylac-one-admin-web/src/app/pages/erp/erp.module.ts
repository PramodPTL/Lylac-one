import { OverlayModule } from '@angular/cdk/overlay';
import { NgModule } from '@angular/core';

import { SharedModule } from '../shared/shared.module';
import { ErpRoutingModule } from './erp-routing.module';
import { ErpComponent } from './erp.component';
import { ErpTableComponent } from './shared/erp-table.component';
import { ErpComboboxComponent } from './shared/erp-combobox.component';
import { ErpProductPickerComponent } from './shared/erp-product-picker.component';
import { ErpChartComponent } from './shared/erp-chart.component';
import { ErpDashboardComponent } from './dashboard/erp-dashboard.component';
import { ErpSettingsComponent } from './settings/erp-settings.component';
import { ErpEmployeesComponent } from './employees/erp-employees.component';
import { ErpAuditComponent } from './audit/erp-audit.component';
import { ErpInventoryComponent } from './inventory/erp-inventory.component';
import { ErpAdjustFormComponent } from './inventory/adjust-form/erp-adjust-form.component';
import { ErpQuarantineFormComponent } from './inventory/quarantine-form/erp-quarantine-form.component';
import { ErpCountsComponent } from './counts/erp-counts.component';
import { ErpCatalogComponent } from './catalog/erp-catalog.component';
import { ErpProductFormComponent } from './catalog/product-form/erp-product-form.component';
import { ErpAccountingComponent } from './accounting/erp-accounting.component';
import { ErpGstComponent } from './gst/erp-gst.component';
import { ErpPurchasingComponent } from './purchasing/erp-purchasing.component';
import { ErpBatchFieldComponent } from './purchasing/batch-field/erp-batch-field.component';
import { ErpSupplierFormComponent } from './purchasing/supplier-form/erp-supplier-form.component';
import { ErpSalesComponent } from './sales/erp-sales.component';
import { ErpCounterComponent } from './sales/counter/erp-counter.component';
import { ErpBatchChoiceComponent } from './sales/counter/batch-choice/erp-batch-choice.component';
import { ErpCustomerPickerComponent } from './sales/counter/customer-picker/erp-customer-picker.component';
import { ErpMedicineSearchComponent } from './sales/counter/medicine-search/erp-medicine-search.component';
import { ErpPaymentComponent } from './sales/counter/payment/erp-payment.component';
import { ErpDocumentsComponent } from './documents/erp-documents.component';
import { ErpImportsComponent } from './imports/erp-imports.component';
import { ErpReportsComponent } from './reports/erp-reports.component';
import { ErpPlatformComponent } from './platform/erp-platform.component';
import { ErpMedicineFormComponent } from './platform/medicines/erp-medicine-form.component';
import { ErpAddFromListComponent } from './catalog/from-list/erp-add-from-list.component';
import { ErpMedicineLoadComponent } from './platform/medicines/erp-medicine-load.component';
import { ErpPlatformMedicinesComponent } from './platform/medicines/erp-platform-medicines.component';
import { ErpPlatformTaxClassesComponent } from './platform/tax-classes/erp-platform-tax-classes.component';
import { ErpMoneyComponent } from './money/erp-money.component';
import { ErpAgeingComponent } from './money/ageing/erp-ageing.component';
import { ErpCategoryFormComponent } from './money/category-form/erp-category-form.component';
import { ErpLedgerComponent } from './accounting/ledger/erp-ledger.component';
import { InrPipe } from './shared/inr.pipe';
import { ErpColumnMatchComponent } from './shared/file-import/erp-column-match.component';
import { ErpUnitSetupComponent } from './shared/unit-setup/erp-unit-setup.component';
import { ErpQuantityFieldComponent } from './shared/quantity-field/erp-quantity-field.component';

/** v2 ERP workspace (docs/v2, plan V1.11): one lazy-loaded area, one route per module screen. */
@NgModule({
  declarations: [
    ErpComponent,
    ErpTableComponent,
    ErpComboboxComponent,
    ErpProductPickerComponent,
    ErpUnitSetupComponent,
    ErpColumnMatchComponent,
    ErpQuantityFieldComponent,
    ErpChartComponent,
    InrPipe,
    ErpDashboardComponent,
    ErpSettingsComponent,
    ErpEmployeesComponent,
    ErpAuditComponent,
    ErpCatalogComponent,
    ErpProductFormComponent,
    ErpInventoryComponent,
    ErpAdjustFormComponent,
    ErpQuarantineFormComponent,
    ErpCountsComponent,
    ErpAccountingComponent,
    ErpLedgerComponent,
    ErpGstComponent,
    ErpPurchasingComponent,
    ErpBatchFieldComponent,
    ErpSupplierFormComponent,
    ErpSalesComponent,
    ErpCounterComponent,
    ErpMedicineSearchComponent,
    ErpBatchChoiceComponent,
    ErpCustomerPickerComponent,
    ErpPaymentComponent,
    ErpMoneyComponent,
    ErpAgeingComponent,
    ErpCategoryFormComponent,
    ErpDocumentsComponent,
    ErpImportsComponent,
    ErpReportsComponent,
    ErpPlatformComponent,
    ErpPlatformTaxClassesComponent,
    ErpPlatformMedicinesComponent,
    ErpMedicineFormComponent,
    ErpAddFromListComponent,
    ErpMedicineLoadComponent,
  ],
  imports: [
    ErpRoutingModule,
    OverlayModule,
    SharedModule,
  ],
})
export class ErpModule { }
