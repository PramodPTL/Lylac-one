import { NgModule } from '@angular/core';
import { CustomersRoutingModule, routedComponents } from './customer-routing.module';
import { SharedModule } from '../shared/shared.module';
import { NbDialogModule } from '@nebular/theme';
import { CustomModule } from '../custom-component/custom.module';
@NgModule({
  declarations: [
    ...routedComponents,
  ],
  imports: [
    CustomersRoutingModule,
    SharedModule,
    NbDialogModule.forChild(),
    CustomModule,
  ],
  exports: [],
})
export class CustomersModule { }
