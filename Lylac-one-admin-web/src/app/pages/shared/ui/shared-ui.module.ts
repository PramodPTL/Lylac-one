import { NgModule } from '@angular/core';
import { RouterModule } from '@angular/router';
import { NbDialogModule } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';

import { ThemeModule } from '../../../@theme/theme.module';
import { ConfirmDialogComponent } from './confirm-dialog/confirm-dialog.component';
import { ConfirmService } from './confirm-dialog/confirm.service';
import { CellDirective } from './data-table/cell.directive';
import { DataTableComponent } from './data-table/data-table.component';
import { FilterBarComponent } from './filter-bar/filter-bar.component';
import { PageHeaderComponent } from './page-header/page-header.component';
import { StatCardComponent } from './stat-card/stat-card.component';
import { EmptyStateComponent } from './states/empty-state.component';
import { ErrorStateComponent } from './states/error-state.component';
import { SkeletonComponent } from './states/skeleton.component';
import { StatusBadgeComponent } from './status-badge/status-badge.component';

const PARTS = [
  CellDirective,
  ConfirmDialogComponent,
  DataTableComponent,
  EmptyStateComponent,
  ErrorStateComponent,
  FilterBarComponent,
  PageHeaderComponent,
  SkeletonComponent,
  StatCardComponent,
  StatusBadgeComponent,
];

/** Building blocks of the token-based screens. SharedModule re-exports it. */
@NgModule({
  declarations: PARTS,
  imports: [NbDialogModule.forChild(), RouterModule, ThemeModule, TranslateModule],
  exports: PARTS,
  providers: [ConfirmService],
})
export class SharedUiModule { }
