import { NgModule } from '@angular/core';

import { CategoriesComponent } from './categories.component';
import { CategoriesRoutingModule } from './categories-routing.module';
import { SharedModule } from '../../shared/shared.module';
import { CategoryCreationComponent } from './category-creation/category-creation.component';
import { CategoriesListComponent } from './categories-list/categories-list.component';
import { CategoriesHierarchyComponent } from './categories-hierarchy/categories-hierarchy.component';
import { ButtonRenderComponent } from './categories-list/button-render.component';
import { CategoryFormComponent } from './category-form/category-form.component';
import { CategoryDetailComponent } from './category-detail/category-detail.component';
import { QuillModule } from 'ngx-quill';
import { NbDialogModule } from '@nebular/theme';
import { TreeModule, TreeDraggedElement } from '@ali-hm/angular-tree-component';


@NgModule({
    declarations: [
        CategoriesComponent,
        CategoryCreationComponent,
        CategoriesListComponent,
        CategoriesHierarchyComponent,
        ButtonRenderComponent,
        CategoryFormComponent,
        CategoryDetailComponent,
    ],
    imports: [
        CategoriesRoutingModule,
        SharedModule,
        QuillModule,
        NbDialogModule.forChild(),
        TreeModule,
    ],
    providers: [TreeDraggedElement],
})

export class CategoriesModule {
}
