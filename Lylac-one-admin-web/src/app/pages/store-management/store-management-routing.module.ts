import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';

import { StoreManagementComponent } from './store-management.component';
import { RetailerComponent } from './retailer/retailer.component';
import { RetailerListComponent } from './retailer-list/retailer-list.component';
import { SuperuserAdminGuard } from '../shared/guards/superuser-admin.guard';
import { SuperuserAdminRetailGuard } from '../shared/guards/superuser-admin-retail.guard';
import { SuperuserAdminRetailStoreGuard } from '../shared/guards/superuser-admin-retail-store.guard';
import { StoreCreationComponent } from './store-creation/store-creation.component';
import { StoresListComponent } from './stores-list/stores-list.component';
import { StoreStorefrontComponent } from './store-storefront/store-storefront.component';
import { StoreDetailInfoComponent } from './store-detail-info/store-detail-info.component';
import { ExitGuard } from '../shared/guards/exit.guard';
import { RetailerStoresComponent } from './retailer-stores/retailer-stores.component';
import { StoreDeliveryComponent } from './store-delivery/store-delivery.component';
import { StoreDirectoryComponent } from './store-directory/store-directory.component';
import { StoreStockComponent } from './store-stock/store-stock.component';
import { StoreOffersComponent } from './store-offers/store-offers.component';
import { StoreReviewsComponent } from './store-reviews/store-reviews.component';
import { PlatformReviewsComponent } from './store-reviews/platform-reviews.component';
import { PlatformArticlesComponent } from './platform-articles/platform-articles.component';
import { PlatformLeadsComponent } from './platform-leads/platform-leads.component';
import { PlatformSupportComponent } from './platform-support/platform-support.component';
import { SettingsComponent } from './settings/settings.component';
import { StoreActivityComponent } from './store-activity/store-activity.component';

const routes: Routes = [
  {
    path: '', component: StoreManagementComponent, children: [
      {
        path: 'settings',
        component: SettingsComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
      },
      {
        path: 'store',
        component: StoreDetailInfoComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
        canDeactivate: [ExitGuard],
      },
      {
        path: 'create-store',
        component: StoreCreationComponent,
        canActivate: [SuperuserAdminRetailGuard],
        canDeactivate: [ExitGuard],
      },
      {
        path: 'stores-list',
        component: StoresListComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        path: 'store-landing/:code',
        component: StoreStorefrontComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
        canDeactivate: [ExitGuard],
      },
      {
        path: 'store/:code',
        component: StoreDetailInfoComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
        canDeactivate: [ExitGuard],
      },
      {
        // the logo is on the storefront page; old links still work
        path: 'store-branding/:code',
        redirectTo: 'store-landing/:code',
      },
      {
        path: 'store-delivery/:code',
        component: StoreDeliveryComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
        canDeactivate: [ExitGuard],
      },
      {
        path: 'store-directory/:code',
        // the API refuses store staff (StoreDirectoryApi)
        component: StoreDirectoryComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        path: 'store-stock/:code',
        // the API refuses store staff (PrivateWriteRoles)
        component: StoreStockComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        // storefront plan R3: hidden and refused by the API while the offers switch is off
        path: 'offers',
        component: StoreOffersComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
      },
      {
        // storefront plan R4: hidden and refused by the API while the reviews switch is off
        path: 'reviews',
        component: StoreReviewsComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
      },
      {
        // Lylac-One's moderation queue; the API lets only the platform admin in
        path: 'platform-reviews',
        component: PlatformReviewsComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        // storefront plan R6: approximate counters; hidden and refused by the API while analytics are off
        path: 'activity',
        component: StoreActivityComponent,
        canActivate: [SuperuserAdminRetailStoreGuard],
      },
      {
        // storefront plan R5: Lylac-One's health article library; platform admin only
        path: 'platform-articles',
        component: PlatformArticlesComponent,
        canActivate: [SuperuserAdminGuard],
        canDeactivate: [ExitGuard],
      },
      {
        // brand site plan 3.2: pharmacies that asked for a demo; the API lets only the platform admin in
        path: 'platform-leads',
        component: PlatformLeadsComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        // brand site plan 4.2: Lylac-One's support inbox; the API lets only the platform admin in
        path: 'platform-support',
        component: PlatformSupportComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        path: 'retailer',
        component: RetailerComponent,
        canActivate: [SuperuserAdminRetailGuard],
      },
      {
        path: 'retailer-list',
        component: RetailerListComponent,
        canActivate: [SuperuserAdminGuard],
      },
      {
        path: 'retailer-stores',
        component: RetailerStoresComponent,
        canActivate: [SuperuserAdminRetailGuard],
      },
    ],
  },
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class StoreManagementRoutingModule {
}
