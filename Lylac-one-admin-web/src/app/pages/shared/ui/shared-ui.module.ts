import { NgModule } from '@angular/core';
import { RouterModule } from '@angular/router';
import { A11yModule } from '@angular/cdk/a11y';
import { CommonModule } from '@angular/common';
import { NbButtonModule, NbDialogModule, NbIconModule } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';

import { ConfirmDialogComponent } from './confirm-dialog/confirm-dialog.component';
import { ConfirmService } from './confirm-dialog/confirm.service';
import { CellDirective } from './data-table/cell.directive';
import { DataTableComponent } from './data-table/data-table.component';
import { DrawerComponent } from './drawer/drawer.component';
import { FilterBarComponent } from './filter-bar/filter-bar.component';
import { PageHeaderComponent } from './page-header/page-header.component';
import { SavedFiltersComponent } from './saved-filters/saved-filters.component';
import { StatCardComponent } from './stat-card/stat-card.component';
import { EmptyStateComponent } from './states/empty-state.component';
import { ErrorStateComponent } from './states/error-state.component';
import { SkeletonComponent } from './states/skeleton.component';
import { StatusBadgeComponent } from './status-badge/status-badge.component';
import { SwitchComponent } from './switch/switch.component';

const PARTS = [
  CellDirective,
  ConfirmDialogComponent,
  DataTableComponent,
  DrawerComponent,
  EmptyStateComponent,
  ErrorStateComponent,
  FilterBarComponent,
  PageHeaderComponent,
  SavedFiltersComponent,
  SkeletonComponent,
  StatCardComponent,
  StatusBadgeComponent,
  SwitchComponent,
];

/** Building blocks of the token-based screens. SharedModule re-exports it; the theme's header uses it too. */
@NgModule({
  declarations: PARTS,
  imports: [
    A11yModule, CommonModule, NbButtonModule, NbDialogModule.forChild(), NbIconModule, RouterModule, TranslateModule,
  ],
  exports: PARTS,
  providers: [ConfirmService],
})
export class SharedUiModule { }
