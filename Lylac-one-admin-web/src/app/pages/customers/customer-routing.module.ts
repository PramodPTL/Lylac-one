import { NgModule } from '@angular/core';
import { Routes, RouterModule } from '@angular/router';

import { ExitGuard } from '../shared/guards/exit.guard';
import { CustomersComponent } from './customer.component';
import { CustomerCreateComponent } from './customer-create/customer-create.component';
import { CustomerDetailsComponent } from './customer-details/customer-details.component';
import { CustomerListComponent } from './customer-list/customer-list.component';

const routes: Routes = [{
  path: '',
  component: CustomersComponent,
  children: [
    {
      path: '',
      redirectTo: 'list',
      pathMatch: 'full',
    },
    {
      path: 'list',
      component: CustomerListComponent,
    },
    {
      path: 'add',
      component: CustomerCreateComponent,
      canDeactivate: [ExitGuard],
    },
    {
      // the API has no way to set a customer's password; customers reset their own
      path: 'set-credentials',
      redirectTo: 'list',
    },
    {
      path: ':id',
      component: CustomerDetailsComponent,
    },
  ],
}];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class CustomersRoutingModule { }
