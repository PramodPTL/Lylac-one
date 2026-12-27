import { NgModule } from '@angular/core';

import { CategoriesComponent } from './categories.component';
import { CategoriesRoutingModule } from './categories-routing.module';
import { SharedModule } from '../../shared/shared.module';
import { CustomModule } from '../../custom-component/custom.module';
import { CategoriesListComponent } from './categories-list/categories-list.component';
import { CategoryFormComponent } from './category-form/category-form.component';
import { QuillModule } from 'ngx-quill';
import { NbDialogModule } from '@nebular/theme';
import { DragDropModule } from '@angular/cdk/drag-drop';


@NgModule({
    declarations: [
        CategoriesComponent,
        CategoriesListComponent,
        CategoryFormComponent,
    ],
    imports: [
        CategoriesRoutingModule,
        SharedModule,
        CustomModule,
        QuillModule,
        NbDialogModule.forChild(),
        DragDropModule,
    ],
})

export class CategoriesModule {
}
