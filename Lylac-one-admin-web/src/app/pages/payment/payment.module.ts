import { NgModule } from '@angular/core';

import { PaymentComponent } from './payment.component';
import { PaymentRoutingModule } from './payment-routing.module';
import { SharedModule } from '../shared/shared.module';
import { NbDialogModule } from '@nebular/theme';
import { CustomModule } from '../custom-component/custom.module';
import { QuillModule } from 'ngx-quill';
import { PaymentMethodsComponent } from './methods/methods.component';
import { ConfigureComponent } from './configure-form/configure.component';
@NgModule({
    declarations: [
        PaymentComponent,
        PaymentMethodsComponent,
        ConfigureComponent,
    ],
    imports: [
        PaymentRoutingModule,
        SharedModule,
        CustomModule,
        NbDialogModule.forChild(),
        QuillModule,
    ],
})
export class PaymentModule { }
