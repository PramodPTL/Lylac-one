import { NgModule } from '@angular/core';

import { CustomModule } from '../custom-component/custom.module';
import { SharedModule } from '../shared/shared.module';
import { CustomerCreateComponent } from './customer-create/customer-create.component';
import { CustomerDetailsComponent } from './customer-details/customer-details.component';
import { CustomerFormComponent } from './customer-form/customer-form.component';
import { CustomerListComponent } from './customer-list/customer-list.component';
import { CustomersRoutingModule } from './customer-routing.module';
import { CustomersComponent } from './customer.component';

@NgModule({
  declarations: [
    CustomersComponent,
    CustomerListComponent,
    CustomerDetailsComponent,
    CustomerCreateComponent,
    CustomerFormComponent,
  ],
  imports: [
    CustomersRoutingModule,
    SharedModule,
    CustomModule,
  ],
})
export class CustomersModule { }
