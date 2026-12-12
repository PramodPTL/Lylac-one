import { NgModule } from '@angular/core';

import { OrdersComponent } from './orders.component';
import { OrdersRoutingModule } from './orders-routing.module';
import { SharedModule } from '../shared/shared.module';
import { OrderListComponent } from './order-list/order-list.component';
import { OrderDetailsComponent } from './order-details/order-details.component';
import { OrderInvoiceComponent } from './order-invoice/order-invoice';
import { OrderHistoryComponent } from './order-history/order-history';
import { OrderTransactionComponent } from './order-transaction/order-transaction';
import { NbDialogModule } from '@nebular/theme';
import { CustomModule } from '../custom-component/custom.module';
@NgModule({
  declarations: [
    OrdersComponent,
    OrderListComponent,
    OrderDetailsComponent,
    OrderInvoiceComponent,
    OrderHistoryComponent,
    OrderTransactionComponent,
  ],
  entryComponents: [
    OrderInvoiceComponent,
    OrderHistoryComponent,
    OrderTransactionComponent,
  ],
  imports: [
    OrdersRoutingModule,

    SharedModule,
    NbDialogModule.forChild(),
    CustomModule,
  ],
})
export class OrdersModule { }
