import { NgModule } from '@angular/core';

import { StoreManagementComponent } from './store-management.component';
import { SharedModule } from '../shared/shared.module';
import { StoreManagementRoutingModule } from './store-management-routing.module';
import { StoreCreationComponent } from './store-creation/store-creation.component';
import { StoresListComponent } from './stores-list/stores-list.component';
import { StoreFormComponent } from './store-form/store-form.component';
import { StoreStorefrontComponent } from './store-storefront/store-storefront.component';
import { QuillModule } from 'ngx-quill';
import { StoreDetailInfoComponent } from './store-detail-info/store-detail-info.component';
import { RetailerComponent } from './retailer/retailer.component';
import { RetailerListComponent } from './retailer-list/retailer-list.component';
import { RetailerStoresComponent } from './retailer-stores/retailer-stores.component';
import { NbDialogModule } from '@nebular/theme';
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
import { DragDropModule } from '@angular/cdk/drag-drop';
import { SectionsEditorComponent } from './store-storefront/sections-editor/sections-editor.component';
import { StorefrontPreviewComponent } from './store-storefront/storefront-preview/storefront-preview.component';
import { ShareStoreComponent } from './store-storefront/share-store/share-store.component';
import { ImagePickerComponent } from './store-storefront/image-picker/image-picker.component';

@NgModule({
  declarations: [
    StoreManagementComponent,
    StoreCreationComponent,
    StoresListComponent,
    StoreFormComponent,
    SectionsEditorComponent,
    StorefrontPreviewComponent,
    ShareStoreComponent,
    StoreFormComponent,
    StoreStorefrontComponent,
    StoreDetailInfoComponent,
    RetailerComponent,
    RetailerListComponent,
    RetailerStoresComponent,
    StoreDeliveryComponent,
    StoreDirectoryComponent,
    StoreStockComponent,
    StoreOffersComponent,
    StoreReviewsComponent,
    PlatformReviewsComponent,
    PlatformArticlesComponent,
    PlatformLeadsComponent,
    PlatformSupportComponent,
    StoreActivityComponent,
    SettingsComponent,
    ImagePickerComponent,
  ],
  imports: [
    StoreManagementRoutingModule,

    /**
     * stop using AGM, incompatible with Angular 11
     * look at @types/googlemaps@
     */
    /**
    AgmCoreModule.forRoot({
      apiKey: environment.googleApiKey,
      libraries: ['places'],
      language: 'en'
    }),
     **/

    SharedModule,
    DragDropModule,
    NbDialogModule.forChild(),
    QuillModule,
  ],
})
export class StoreManagementModule {
}
