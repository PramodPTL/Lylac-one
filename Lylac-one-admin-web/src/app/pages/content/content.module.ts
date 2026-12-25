import { NgModule } from '@angular/core';
import { ContentRoutingModule, routedComponents } from './content-routing.module';
import { SharedModule } from '../shared/shared.module';
import { NbDialogModule } from '@nebular/theme';
import { QuillModule } from 'ngx-quill';
import { CustomModule } from '../custom-component/custom.module';
@NgModule({
  declarations: [
    ...routedComponents,
  ],
  imports: [
    ContentRoutingModule,
    SharedModule,
    NbDialogModule.forChild(),
    QuillModule,
    CustomModule,
  ],
})
export class ContentModule { }
