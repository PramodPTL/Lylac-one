import { Component, EventEmitter, Input, OnChanges, OnInit, Output } from '@angular/core';
import { UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { forkJoin, Observable, of } from 'rxjs';
import { catchError, finalize } from 'rxjs/operators';

import { ConfigService } from '../../shared/services/config.service';
import { SecurityService } from '../../shared/services/security.service';
import { StorageService } from '../../shared/services/storage.service';
import { UserService } from '../../shared/services/user.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { asList } from '../../shared/utils/as-list';
import { validators } from '../../shared/validation/validators';
import { StoreService } from '../../store-management/services/store.service';
import { Group, RoleChoice, roleChoices, rolesOf } from '../roles';

/** What the API accepts: 6 to 12 characters with a capital letter, a small letter and a digit. */
export const PASSWORD_RULE = '^(?=[^A-Z]*[A-Z])(?=[^a-z]*[a-z])(?=[^0-9]*[0-9]).{6,12}$';

/** An admin user: name, store, sign-in and roles. Without a user it makes a new one. */
@Component({
  selector: 'ngx-user-form',
  templateUrl: './user-form.component.html',
  styleUrls: ['./user-form.component.scss'],
  standalone: false,
})
export class UserFormComponent implements OnInit, OnChanges {
  /** The user as the API returned it; none for a new user. */
  @Input() user: any;
  /** The store a new user starts in. */
  @Input() store: string;
  /** The store of the user that was made or changed. */
  @Output() saved = new EventEmitter<string>();

  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();

  form: UntypedFormGroup;
  languages: string[] = [];
  stores: any[] = [];
  roles: RoleChoice[] = [];
  loading = true;
  saving = false;
  emailTaken = false;
  rolesMissing = false;
  rolesChanged = false;
  /** The list of all roles could not be read, so none can be given. */
  rolesFailed = false;

  private groups: Group[] = [];

  constructor(
    private fb: UntypedFormBuilder,
    private configService: ConfigService,
    private storeService: StoreService,
    private storageService: StorageService,
    private securityService: SecurityService,
    private userService: UserService,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  get isNew(): boolean {
    return !this.user?.id;
  }

  get self(): boolean {
    return !this.isNew && this.user.id === Number(this.userService.getUserId());
  }

  /** Only a platform admin changes a platform admin. */
  get readOnly(): boolean {
    return rolesOf(this.user).includes('SUPERADMIN') && !this.isSuperAdmin;
  }

  /** The API moves only other people, and only for the platform admin. */
  get canChooseStore(): boolean {
    return !this.self && (this.isNew || this.isSuperAdmin);
  }

  get dirty(): boolean {
    return !!this.form?.dirty || this.rolesChanged;
  }

  ngOnChanges() {
    this.fill();
    this.fillRoles();
  }

  ngOnInit() {
    this.languages = this.configService.getListOfGlobalLanguages().map(language => language.code);
    this.load();
  }

  load() {
    forkJoin([
      this.configService.getListOfGroups().pipe(catchError(() => of(null))),
      // not every role may list stores; the user's own store is then the only choice
      // the API answers 10 stores unless asked for more; 200 is its largest page (ADR 0050)
      this.storeService.getListOfMerchantStoreNames({ store: this.storageService.getMerchant(), count: 200 })
        .pipe(catchError(() => of([]))),
    ]).subscribe(([groups, stores]) => {
      this.groups = asList(groups);
      // nobody changes their own roles, so there the user's own are enough
      this.rolesFailed = !groups && !this.self;
      const current = this.form.get('store').value;
      this.stores = asList<any>(stores);
      if (current && !this.stores.some(s => s.code === current)) {
        this.stores = [{ code: current, name: current }, ...this.stores];
      }
      this.fillRoles();
      this.loading = false;
    });
  }

  wrong(path: string, error?: string): boolean {
    const control = this.form.get(path);
    return control.touched && (error ? control.hasError(error) : control.invalid);
  }

  toggleRole(role: RoleChoice) {
    role.checked = !role.checked;
    this.rolesChanged = true;
    this.rolesMissing = false;
  }

  checkEmail() {
    const email = this.form.get('emailAddress');
    this.emailTaken = false;
    if (email.valid && email.value !== this.user?.emailAddress) {
      this.userService.checkIfUserExist({ unique: email.value, merchant: this.form.get('store').value })
        .subscribe(res => this.emailTaken = !!res?.exists);
    }
  }

  /** For the page's leave question. */
  canLeave(): Observable<boolean> {
    return !this.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  save() {
    this.form.markAllAsTouched();
    const groups = this.roles.filter(role => role.checked).map(({ id, name }) => ({ id, name }));
    this.rolesMissing = !groups.length;
    if (this.form.invalid || this.rolesMissing || this.emailTaken) {
      this.toastr.error(this.translate.instant('STORE_FORM.FIX_ERRORS'));
      return;
    }
    const { password, repeatPassword, ...value } = this.form.getRawValue();
    const body = { ...value, userName: value.emailAddress, groups };
    const isNew = this.isNew;
    this.saving = true;
    // a password is changed only by its owner, on the password page, so an update sends none
    (isNew
      ? this.userService.createUser({ ...body, password, repeatPassword }, value.store)
      : this.userService.updateUser(this.user.id, body, value.store)
    ).pipe(finalize(() => this.saving = false)).subscribe({
      next: () => {
        this.markSaved();
        this.toastr.success(this.translate.instant(isNew ? 'USER_FORM.USER_CREATED' : 'USER_FORM.USER_UPDATED'));
        this.saved.emit(value.store);
      },
      // the global error interceptor says why
      error: () => { },
    });
  }

  markSaved() {
    this.form.markAsPristine();
    this.rolesChanged = false;
  }

  private fill() {
    const user = this.user || {};
    this.form = this.fb.group({
      firstName: [user.firstName || '', Validators.required],
      lastName: [user.lastName || '', Validators.required],
      store: [
        { value: user.merchant || this.store || this.storageService.getMerchant(), disabled: !this.canChooseStore },
        Validators.required,
      ],
      emailAddress: [user.emailAddress || '',
        [Validators.required, Validators.email, Validators.pattern(validators.emailPattern)]],
      // an inactive account cannot sign in, so a new one starts active; nobody locks themselves out
      active: [{ value: this.isNew || !!user.active, disabled: this.self }],
      defaultLanguage: [user.defaultLanguage || 'en', Validators.required],
      ...(this.isNew ? {
        password: ['', [Validators.required, Validators.pattern(PASSWORD_RULE)]],
        repeatPassword: ['', Validators.required],
      } : {}),
    }, {
      validators: (group: UntypedFormGroup) =>
        group.get('password')?.value === group.get('repeatPassword')?.value ? null : { notSame: true },
    });
    if (this.readOnly) {
      this.form.disable();
    }
  }

  private fillRoles() {
    // without the list of all roles, those of the user are still shown
    const groups = this.groups.length ? this.groups
      : rolesOf(this.user).map(name => this.user.groups.find((group: Group) => group.name === name));
    this.roles = roleChoices(groups, this.user, { isSuperAdmin: this.isSuperAdmin, self: this.self });
    this.rolesChanged = false;
  }
}
