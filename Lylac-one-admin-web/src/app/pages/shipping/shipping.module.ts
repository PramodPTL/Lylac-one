import { NgModule } from '@angular/core';
import { ShippingRoutingModule, routedComponents } from './shipping-routing.module';
import { SharedModule } from '../shared/shared.module';
import { TransferBoxModule } from './transferlistbox/transferlistbox.module';
import { QueryBuilderModule } from 'angular2-query-builder';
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
    QueryBuilderModule,
    CustomModule,
    QuillModule,
  ],
  exports: [],
})
export class ShippingModule { }
