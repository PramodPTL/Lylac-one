import { RouterModule, Routes } from '@angular/router';
import { NgModule } from '@angular/core';


import { PagesComponent } from './pages.component';
import { NotFoundComponent } from './shared/components/not-found/not-found.component';
import { FiveHundredComponent } from './shared/components/five-hundred/five-hundred.component';
import { RoleGuard } from './shared/guards/role.guard';
import { SuperadminStoreRetailCatalogueGuard } from './shared/guards/superadmin-store-retail-catalogue.guard';

const routes: Routes = [{
  path: '',
  component: PagesComponent,
  children: [
    {
      path: 'home',
      loadChildren: () => import('./home/home.module').then((m) => m.HomeModule),
    },
    {
      path: 'orders',
      canActivate: [RoleGuard],
      data: { roles: ['isAdminOrder'] },
      loadChildren: () => import('./orders/orders.module').then((m) => m.OrdersModule),
    },
    {
      path: 'user-management',
      loadChildren: () => import('./user-management/user-management.module').then((m) => m.UserManagementModule),
    },
    {
      path: 'store-management',
      loadChildren: () => import('./store-management/store-management.module').then((m) => m.StoreManagementModule),
    },
    {
      path: 'catalogue',
      canActivate: [SuperadminStoreRetailCatalogueGuard],
      loadChildren: () => import('./catalogue/catalogue.module').then((m) => m.CatalogueModule),
    },
    {
      path: 'content',
      canActivate: [RoleGuard],
      data: { roles: ['isAdminContent'] },
      loadChildren: () => import('./content/content.module').then((m) => m.ContentModule),
    },
    {
      path: 'shipping',
      canActivate: [RoleGuard],
      data: { roles: ['isAdminStore'] },
      loadChildren: () => import('./shipping/shipping.module').then((m) => m.ShippingModule),
    },
    {
      path: 'payment',
      canActivate: [RoleGuard],
      data: { roles: ['isAdminStore'] },
      loadChildren: () => import('./payment/payment.module').then((m) => m.PaymentModule),
    },
    {
      path: 'tax-management',
      canActivate: [RoleGuard],
      data: { roles: ['isAdminStore'] },
      loadChildren: () => import('./tax-management/tax-management.module').then((m) => m.TaxManagementModule),
    },
    {
      path: 'customer',
      canActivate: [RoleGuard],
      data: { roles: ['isAdminOrder'] },
      loadChildren: () => import('./customers/customer.module').then((m) => m.CustomersModule),
    },
    {
      // v2 ERP workspace (docs/v2); the backend checks business, branch, plan and permission
      path: 'erp',
      loadChildren: () => import('./erp/erp.module').then((m) => m.ErpModule),
    },
    {
      path: 'error-500',
      component: FiveHundredComponent,
    },
    {
      path: '',
      redirectTo: 'home',
      pathMatch: 'full',
    },
    {
      path: '**',
      component: NotFoundComponent,
    },
  ],
}];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class PagesRoutingModule {
}
