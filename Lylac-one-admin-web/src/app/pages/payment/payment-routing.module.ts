import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';

import { PaymentComponent } from './payment.component';
import { PaymentMethodsComponent } from './methods/methods.component';
import { ConfigureComponent } from './configure-form/configure.component';
import { ExitGuard } from '../shared/guards/exit.guard';
import { NotFoundComponent } from '../shared/components/not-found/not-found.component';


const routes: Routes = [
  {
    path: '', component: PaymentComponent, children: [
      {
        path: '',
        redirectTo: 'methods',
        pathMatch: 'full',
      },
      {
        path: 'methods',
        component: PaymentMethodsComponent,
      },
      {
        path: 'configure/:id',
        component: ConfigureComponent,
        canDeactivate: [ExitGuard],
      },
      {
        path: '**',
        component: NotFoundComponent,
      },
    ],
  },
];


@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class PaymentRoutingModule {
}
