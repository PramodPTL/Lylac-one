import { NgModule } from '@angular/core';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { NbDialogRef, NbDialogService } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

/**
 * What a screen's "should create" spec needs to build the screen on its own: translations,
 * a router (ActivatedRoute, Router, Location), forms, and stand-ins for the Nebular dialog and
 * the toastr service, which need the app's root modules. HTTP stays offline (src/test.ts).
 * Use with schemas: [NO_ERRORS_SCHEMA] so Nebular and table elements need not be declared.
 */
@NgModule({
  imports: [TranslateModule.forRoot(), RouterModule.forRoot([]), FormsModule, ReactiveFormsModule],
  exports: [TranslateModule, RouterModule, FormsModule, ReactiveFormsModule],
  providers: [
    { provide: NbDialogService, useValue: { open: () => ({ onClose: of(false) }) } },
    { provide: NbDialogRef, useValue: { close: () => {} } },
    { provide: ToastrService, useValue: { success: () => {}, error: () => {}, warning: () => {}, info: () => {} } },
  ],
})
export class AdminTestingModule {}
