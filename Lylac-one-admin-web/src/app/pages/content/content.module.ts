import { NgModule } from '@angular/core';
import { ContentRoutingModule, routedComponents } from './content-routing.module';
import { SharedModule } from '../shared/shared.module';
import { QueryBuilderModule } from 'angular2-query-builder';
import { NbDialogModule } from '@nebular/theme';
import { NgxDropzoneModule } from 'ngx-dropzone';
import { LightboxModule } from 'ngx-lightbox';
import { FileManagerModule } from 'ng6-file-man';
import { QuillModule } from 'ngx-quill';
import { CustomModule } from '../custom-component/custom.module';
@NgModule({
  declarations: [
    ...routedComponents,
  ],
  imports: [
    ContentRoutingModule,
    SharedModule,
    FileManagerModule,
    QueryBuilderModule,
    NbDialogModule.forChild(),
    QuillModule,
    NgxDropzoneModule,
    LightboxModule,
    CustomModule,
  ],
})
export class ContentModule { }
