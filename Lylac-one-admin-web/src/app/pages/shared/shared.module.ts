import { QuillLabelsDirective } from './editor/quill-labels.directive';
import { NgModule } from '@angular/core';
import { CommonModule, CurrencyPipe } from '@angular/common';
import { RouterModule } from '@angular/router';

import { ThemeModule } from '../../@theme/theme.module';
import { Angular2SmartTableModule } from 'angular2-smart-table';
import { NbSpinnerModule, NbTreeGridComponent, NbTreeGridModule } from '@nebular/theme';
import { NotFoundComponent } from './components/not-found/not-found.component';
import { FiveHundredComponent } from './components/five-hundred/five-hundred.component';
import { TranslateModule } from '@ngx-translate/core';
import { RightSidemenuComponent } from './components/right-sidemenu/right-sidemenu.component';
import { ImageUploadingComponent } from './components/image-uploading/image-uploading.component';
import { ShowcaseDialogComponent } from './components/showcase-dialog/showcase-dialog.component';
import { PaginatorComponent } from './components/paginator/paginator.component';
import { BackButtonComponent } from './components/back-button/back-button.component';
import { ValidateNumberDirective } from './validation/validate-number.directive';
import { PasswordPromptComponent } from './components/password-prompt/password-prompt';
import { PickListComponent } from './components/pick-list/pick-list.component';
import { FileDropZoneComponent } from './components/file-drop-zone/file-drop-zone.component';
import { ImagePreviewDialogComponent } from './components/image-preview-dialog/image-preview-dialog.component';
import { DragDropModule } from '@angular/cdk/drag-drop';
import { SharedUiModule } from './ui/shared-ui.module';
import { EntityImageComponent } from './components/entity-image/entity-image.component';


@NgModule({
    declarations: [
        RightSidemenuComponent,
        NotFoundComponent,
        FiveHundredComponent,
        ImageUploadingComponent,
        ShowcaseDialogComponent,
        PasswordPromptComponent,
        PaginatorComponent,
        BackButtonComponent,
        ValidateNumberDirective,
        QuillLabelsDirective,
        PickListComponent,
        FileDropZoneComponent,
        ImagePreviewDialogComponent,
        EntityImageComponent,
    ],
    imports: [
        CommonModule,
        RouterModule,
        NbTreeGridModule,
        Angular2SmartTableModule,
        ThemeModule,
        NbSpinnerModule,
        TranslateModule,
        DragDropModule,
        SharedUiModule,
    ],
    exports: [
        QuillLabelsDirective,
        SharedUiModule,
        Angular2SmartTableModule,
        ThemeModule,
        NbSpinnerModule,
        TranslateModule,
        RightSidemenuComponent,
        NotFoundComponent,
        FiveHundredComponent,
        ImageUploadingComponent,
        ShowcaseDialogComponent,
        PaginatorComponent,
        BackButtonComponent,
        NbTreeGridModule,
        NbTreeGridComponent,
        PickListComponent,
        FileDropZoneComponent,
        ImagePreviewDialogComponent,
        ValidateNumberDirective,
        EntityImageComponent,
        // EqualValidator
    ],
    providers: [CurrencyPipe],
})
export class SharedModule {
}
