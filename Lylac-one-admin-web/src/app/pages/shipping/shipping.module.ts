import { NgModule } from '@angular/core';
import { ShippingRoutingModule, routedComponents } from './shipping-routing.module';
import { SharedModule } from '../shared/shared.module';
import { TransferBoxModule } from './transferlistbox/transferlistbox.module';
import { NgxAngularQueryBuilderModule } from 'ngx-angular-query-builder';
import { CustomModule } from '../custom-component/custom.module';
import { QuillModule } from 'ngx-quill';
@NgModule({
  declarations: [
    ...routedComponents,
    // OriginComponent
  ],
  imports: [
    ShippingRoutingModule,
    SharedModule,
    TransferBoxModule,
    NgxAngularQueryBuilderModule,
    CustomModule,
    QuillModule,
  ],
  exports: [],
})
export class ShippingModule { }
