import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';

import { CategoriesComponent } from './categories.component';
import { CategoriesListComponent } from './categories-list/categories-list.component';

const routes: Routes = [
  {
    path: '',
    component: CategoriesComponent,
    children: [
      {
        path: '',
        redirectTo: 'categories-list',
        pathMatch: 'full',
      },
      {
        path: 'categories-list',
        component: CategoriesListComponent,
      },
      // the former pages: the tree with its drawer open, or just the tree
      { path: 'create-category', component: CategoriesListComponent, data: { create: true } },
      { path: 'category/:id', component: CategoriesListComponent },
      { path: 'categories-hierarchy', redirectTo: 'categories-list' },
    ],
  },
];


@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class CategoriesRoutingModule {
}
