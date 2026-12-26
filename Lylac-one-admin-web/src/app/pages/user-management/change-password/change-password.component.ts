import { Component } from '@angular/core';
import { AbstractControl, FormBuilder, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { UserService } from '../../shared/services/user.service';
import { PASSWORD_RULE } from '../user-form/user-form.component';

const sameTwice = (group: AbstractControl) =>
  group.get('newPassword').value === group.get('confirmNewPassword').value ? null : { notSame: true };

/** Your own password. */
@Component({
  selector: 'ngx-change-password',
  templateUrl: './change-password.component.html',
  styleUrls: ['./change-password.component.scss'],
  standalone: false,
})
export class ChangePasswordComponent {
  readonly form = this.fb.group({
    password: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.pattern(PASSWORD_RULE)]],
    confirmNewPassword: ['', Validators.required],
  }, { validators: sameTwice });

  saving = false;
  /** The API did not accept the current password. */
  refused = false;

  constructor(
    private userService: UserService,
    private fb: FormBuilder,
    private router: Router,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  wrong(field: string): boolean {
    const control = this.form.get(field);
    return control.touched && control.invalid;
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    this.saving = true;
    this.refused = false;
    const { password, newPassword } = this.form.value;
    this.userService.updatePassword(this.userService.getUserId(), { password, changePassword: newPassword }).subscribe({
      next: () => {
        this.saving = false;
        this.toastr.success(this.translate.instant('USER.PASSWORD_CHANGED'));
        this.router.navigate(['/pages/user-management/profile']);
      },
      error: error => {
        this.saving = false;
        // the API answers 400 when the current password is wrong; the error interceptor reports the rest
        this.refused = error?.status === 400;
        if (this.refused) {
          this.toastr.error(this.translate.instant('USER_CHANGE_PASSWORD.WRONG'));
        }
      },
    });
  }
}
