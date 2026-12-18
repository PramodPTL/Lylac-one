import { Directive, NgModule, forwardRef } from '@angular/core';
import { ControlValueAccessor, FormsModule, NG_VALUE_ACCESSOR, ReactiveFormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { NbDialogRef, NbDialogService } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

/**
 * Stands in for the form value accessors of Nebular's checkbox, select, toggle and radio group,
 * which the specs don't import, so form controls bound to those elements still build.
 */
@Directive({
  selector:
    'nb-checkbox[formControlName],nb-checkbox[ngModel],nb-select[formControlName],nb-select[ngModel],' +
    'nb-toggle[formControlName],nb-toggle[ngModel],nb-radio-group[formControlName],nb-radio-group[ngModel]',
  standalone: false,
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => NebularValueAccessorStub), multi: true }],
})
export class NebularValueAccessorStub implements ControlValueAccessor {
  writeValue(): void {}
  registerOnChange(): void {}
  registerOnTouched(): void {}
}

/**
 * What a screen's "should create" spec needs to build the screen on its own: translations,
 * a router (ActivatedRoute, Router, Location), forms, and stand-ins for the Nebular dialog and
 * the toastr service, which need the app's root modules. HTTP stays offline (src/test.ts).
 * Use with schemas: [NO_ERRORS_SCHEMA] so Nebular and table elements need not be declared.
 */
@NgModule({
  declarations: [NebularValueAccessorStub],
  imports: [TranslateModule.forRoot(), RouterModule.forRoot([]), FormsModule, ReactiveFormsModule],
  exports: [NebularValueAccessorStub, TranslateModule, RouterModule, FormsModule, ReactiveFormsModule],
  providers: [
    { provide: NbDialogService, useValue: { open: () => ({ onClose: of(false) }) } },
    { provide: NbDialogRef, useValue: { close: () => {} } },
    { provide: ToastrService, useValue: { success: () => {}, error: () => {}, warning: () => {}, info: () => {} } },
  ],
})
export class AdminTestingModule {}
