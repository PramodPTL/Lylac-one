import { ChangeDetectorRef, Component, Input, OnInit } from '@angular/core';
import { UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { Router, UrlTree } from '@angular/router';

import { ConfigService } from '../../shared/services/config.service';
import { UserService } from '../../shared/services/user.service';
import { User } from '../../shared/models/user';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { StoreService } from '../../store-management/services/store.service';
import { SecurityService } from '../../shared/services/security.service';
import { StorageService } from '../../shared/services/storage.service';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { asList } from '../../shared/utils/as-list';

interface UserGroup {
  id: number;
  name: string;
  type?: string;
  checked: boolean;
  disabled: boolean;
}

interface UserRoles {
  isSuperadmin?: boolean;
  isAdminRetail?: boolean;
  isRetailerAdmin?: boolean;
  isRetailAdmin?: boolean;
  isAdmin?: boolean;
}

interface StoreInfo {
  code: string;
}

interface GroupRule {
  key: string;
  checked: boolean;
  disabled: boolean;
}

interface GroupRuleSet {
  rules: GroupRule[];
}

interface SideMenuLink {
  id: string;
  title: string;
  key: string;
  link: string;
}

@Component({
    selector: 'ngx-user-form',
    templateUrl: './user-form.component.html',
    styleUrls: ['./user-form.component.scss'],
    standalone: false,
})
export class UserFormComponent implements OnInit {
  form: UntypedFormGroup | undefined;
  @Input() title: string | undefined;
  private _user: User | undefined;

  @Input()
  set user(user: User) {
    this._user = user;
  }

  get user(): User | undefined {
    return this._user;
  }

  languages: ReturnType<ConfigService['getListOfGlobalLanguages']> = [];
  groups: UserGroup[] = [];
  canRemove = true;
  canEdit = true;
  errorMessage: string | undefined;
  selfEdit = false;
  groupEdit = true;
  superAdmin = false;
  pwdPattern = '^(?=[^A-Z]*[A-Z])(?=[^a-z]*[a-z])(?=[^0-9]*[0-9]).{6,12}$'; //TODO env variable
  emailPattern =
    '^([a-zA-Z0-9_\\-\\.]+)@([a-zA-Z0-9_\\-\\.]+)\\.([a-zA-Z]{2,5})$'; //TODO env variable
  stores: StoreInfo[] = [];
  tree: UrlTree | undefined;
  store: string | null = null;
  selectedItem = '0';
  sidemenuLinks: SideMenuLink[] = [
    {
      id: '0',
      title: 'COMPONENTS.MY_PROFILE',
      key: 'COMPONENTS.MY_PROFILE',
      link: '/pages/user-management/profile',
    },
    {
      id: '1',
      title: 'COMPONENTS.CHANGE_PASSWORD',
      key: 'COMPONENTS.CHANGE_PASSWORD',
      link: '/pages/user-management/change-password',
    },
  ];

  // user's roles
  roles: UserRoles;
  /**
   * RULES
   */
  // rules for user's group
  /**
   * super admin
   * admin
   * can change other users password
   */

  /**
   * Can't change self store even if super admin
   */
  rules: Record<string, GroupRuleSet> = {
    ADMIN_RETAILER: {
      rules: [
        { key: 'ADMIN_STORE', checked: false, disabled: true },
        { key: 'ADMIN_RETAILER', checked: false, disabled: false },
      ],
    },
    ADMIN_STORE: {
      rules: [
        { key: 'ADMIN_STORE', checked: false, disabled: false },
        { key: 'ADMIN_RETAILER', checked: false, disabled: true },
      ],
    },
  };
  isEmaillUnique = true;
  loader = false;

  constructor(
    private fb: UntypedFormBuilder,
    private configService: ConfigService,
    private userService: UserService,
    private storeService: StoreService,
    private storageService: StorageService,
    private securityService: SecurityService,
    private router: Router,
    private cdr: ChangeDetectorRef,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {
    const roles: string | null = localStorage.getItem('roles');

    this.roles = roles ? JSON.parse(roles) : [];
  }

  ngOnInit() {
    //if not user self remove user
    this._user && this._user.id === +this.userService.getUserId()
      ? (this.canRemove = false)
      : (this.canRemove = true);
    this.selfEdit =
      !!this._user && this._user.id === +this.userService.getUserId();

    //don't show remove when creating a new user
    if (!this._user) {
      this.canRemove = false;
    }

    if (this._user) {
      asList(this._user.groups).forEach((uGroup: any) => {
        if (uGroup['name'] === 'SUPERADMIN') {
          this.canRemove = false;
          this.canEdit = true;
          this.superAdmin = true;
          if (!this.roles.isSuperadmin) {
            this.groupEdit = false;
            this.canEdit = false;
          }
        }
      });
    }

    this.loader = true;
    this.createForm();

    if (!this._user) {
      //if a new user add validation to password
      this.form
        ?.get('password')
        ?.setValidators([
          Validators.required,
          Validators.pattern(this.pwdPattern),
        ]);
      this.form?.get('repeatPassword')?.setValidators([Validators.required]);
    }

    this.store = this.storageService.getMerchant();
    //const languages = this.configService.getMerchantListOfSupportedLanguages();
    const languages = this.configService.getListOfGlobalLanguages();
    const groups$ = this.configService.getListOfGroups();
    // not every role may list stores; the form still has to load for those users
    const stores$ = this.storeService.getListOfMerchantStoreNames({
      store: this.store,
    }).pipe(catchError(() => of([])));
    forkJoin([groups$, stores$]).subscribe(([groups, stores]) => {
      // fill languages
      this.languages = [...languages];

      //current store
      //console.log('Current store -> ' + this.store);
      /**
       * Admin and superadmin can create users
       * Only superadmin can create admins. Usually superadmin creates a store and the
       * a user as store administration. Admin user can then create users for that store
       * with lower privileges
       */
      //*br1* only superadmin and retailer admin can see all stores
      //*br2* if store has child, can view childs also when not superadmin
      //*br3* only superadmin can create an admin.

      // fill stores
      this.stores = [...asList(stores)];

      //console.log('List stores -> ' + JSON.stringify(this.stores));

      //from the list select current store
      const uStore = this.stores.find((s) => s.code === this.store);
      //console.log('Selected store -> ' + uStore.code);

      //const uStore = this.stores.find((this.store) => store.code === this.form.value.store);
      this.chooseMerchant(this.store);
      //*br2* not activated

      //console.log(this.roles);

      this.roles.isSuperadmin || this.roles.isAdminRetail || this.roles.isAdmin
        ? this.form?.get('store')?.enable()
        : this.form?.get('store')?.disable();

      // fill groups
      asList(groups).forEach((el: any) => {
        el.checked = false;
        el.disabled = false;
        if (el.name === 'SUPERADMIN') {
          el.disabled = true;
        }
        if (el.name === 'ADMIN_RETAILER') {
          if (this.securityService.hasRetailAdminRole()) {
            el.disabled = true;
          }
        }
        if (el.name === 'ADMIN') {
          //br3
          if (!this.securityService.isSuperAdmin()) {
            el.disabled = true;
          }
        }
      });
      this.groups = asList(groups).filter((t: any) => t.type === 'ADMIN');
      if (this._user) {
        const roleRetail = this._user.groups.find(
          (el: any) => el.name === 'ADMIN_RETAILER',
        );
        const roleStore = this._user.groups.find(
          (el: any) => el.name === 'ADMIN_STORE',
        );
        if (roleRetail) {
          this.checkRules(roleRetail['name']);
        } else if (roleStore) {
          this.checkRules(roleStore['name']);
        }
        asList(this._user.groups).forEach((uGroup: any) => {
          this.groups.forEach((group) => {
            if (group.name === 'SUPERADMIN') {
              group.disabled = true;
            }
            //check this group if usr has it
            if (uGroup['name'] === group.name) {
              group.checked = true;
              group.disabled = false;
            }
            //self can't edit its groups
            if (this.selfEdit) {
              //self cannot edit its own group
              group.disabled = true;
            }
            if (!this.groupEdit) {
              group.disabled = true;
            }
          });
        });
        this.fillForm();
      }
      this.loader = false;
    });
  }
  checkPasswords(group: UntypedFormGroup) {
    // here we have the 'passwords' group
    const password = group.get('password')?.value;
    const confirmPassword = group.get('repeatPassword')?.value;
    return password === confirmPassword ? null : { notSame: true };
  }
  private createForm() {
    this.form = this.fb.group(
      {
        firstName: ['', [Validators.required]],
        lastName: ['', [Validators.required]],
        store: [''],
        userName: [''],
        emailAddress: [
          '',
          [
            Validators.required,
            Validators.email,
            Validators.pattern(this.emailPattern),
          ],
        ],
        password: [''],
        repeatPassword: [''],
        // an inactive account cannot sign in, so a new one starts active
        active: [true],
        defaultLanguage: ['', [Validators.required]],
        groups: [[]],
      },
      { validators: this.checkPasswords },
    );
  }

  get firstName() {
    return this.form?.get('firstName');
  }

  get lastName() {
    return this.form?.get('lastName');
  }

  get emailAddress() {
    return this.form?.get('emailAddress');
  }

  get password() {
    return this.form?.get('password');
  }
  get repeatPassword() {
    return this.form?.get('repeatPassword');
  }

  get defaultLanguage() {
    return this.form?.get('defaultLanguage');
  }

  get userGroups() {
    return this.form?.get('groups');
  }

  fillForm() {
    this.form?.get('password')?.clearValidators();
    this.form?.patchValue({
      firstName: this._user?.firstName,
      lastName: this._user?.lastName,
      store: this._user?.merchant,
      userName: '',
      password: '',
      repeatPassword: '',
      emailAddress: this._user?.emailAddress,
      active: this._user?.active,
      defaultLanguage: this._user?.defaultLanguage,
      groups: [...(this._user?.groups ?? [])],
    });
    this.roles.isSuperadmin || this.roles.isRetailerAdmin
      ? this.form?.controls['store'].enable()
      : this.form?.controls['store'].disable();
    this.cdr.detectChanges();
    this.findInvalidControls();
  }

  save() {
    this.loader = true;
    let store = this.form?.value.store;
    if (!store) {
      store = this.store;
    }
    if (
      this.form?.value.store === '' &&
      (this.roles.isSuperadmin || this.roles.isRetailerAdmin)
    ) {
      this.toastr.error(this.translate.instant('USER_FORM.STORE_REQUIRED'));
      this.loader = false;
      return;
    }

    if (!this.form?.value.store && this.user) {
      store = this.user.merchant;
    }

    if (!this.isEmaillUnique) {
      this.toastr.error(this.translate.instant('USER_FORM.EMAIL_EXISTS'));
      this.loader = false;
      return;
    }
    const newGroups: { id: number; name: string }[] = [];
    this.groups.forEach((el) => {
      if (el.checked) {
        newGroups.push({ id: el.id, name: el.name });
      }
    });
    this.form?.patchValue({ groups: newGroups });
    this.form?.patchValue({ userName: this.form?.value.emailAddress });
    if (this.form?.value.groups.length === 0) {
      this.toastr.warning(
        this.translate.instant('COMMON.ADDING_USER_GROUPS_ERROR'),
      );
      this.loader = false;
      return;
    }
    if (this._user && this._user.id) {
      // the API only changes a password through the password endpoint, by its owner
      const changes = { ...this.form?.value };
      delete changes.password;
      delete changes.repeatPassword;
      this.userService
        .updateUser(+this._user.id, changes, store)
        .subscribe(
          (res) => {
            this.toastr.success(
              this.translate.instant('USER_FORM.USER_UPDATED'),
            );
            this.loader = false;
          },
          (err) => {
            this.errorMessage = err.message;
            this.toastr.error(this.errorMessage);
            this.loader = false;
            return;
          },
        );
    } else {
      this.userService.createUser(this.form?.value, store).subscribe(
        (res) => {
          this.loader = false;
          this.toastr.success(this.translate.instant('USER_FORM.USER_CREATED'));
          this.router.navigate(['pages/user-management/users']);
        },
        (err) => {
          this.errorMessage = err.message;
          this.toastr.error(this.errorMessage);
          this.loader = false;
          return;
        },
      );
    }
  }

  remove() {
    const store = this.user?.merchant;
    this.userService.deleteUser(this._user?.id, store).subscribe((res) => {
      this.toastr.success(this.translate.instant('USER_FORM.USER_REMOVED'));
      this.router.navigate(['pages/user-management/users']);
    });
  }

  public findInvalidControls() {
    const invalid = [];
    const controls = this.form?.controls;
    for (const name in controls) {
      if (controls[name].invalid) {
        invalid.push(name);
      }
    }
  }

  chooseMerchant(merchant?: any, role?: any) {
    this.store = merchant;
    //this.checkRules(role);
  }

  delete() {
    //cannot remove superadmin
    //cannot remove self
    if (this.selfEdit) {
      this.toastr.error(this.translate.instant('USER.CANNOT_REMOVE_SELF'));
      return;
    }

    if (this.superAdmin) {
      this.toastr.error(this.translate.instant('USER.CANNOT_REMOVE_SELF'));
      return;
    }

    this.userService
      .deleteUser(this._user?.id, this._user?.merchant || this.storageService.getMerchant())
      .subscribe((data) => {
        this.toastr.success(this.translate.instant('USER_FORM.USER_REMOVED'));
        this.router.navigate(['pages/user-management/users']);
      });
  }

  checkEmail(event?: any) {
    const email = event?.target?.value;
    const store =
      (this.form?.value && this.form?.value.store) ||
      (this._user && this._user.merchant);
    if (email !== '') {
      this.userService
        .checkIfUserExist({ unique: email, merchant: store })
        .subscribe((res) => {
          if (this._user && this._user.emailAddress === email) {
            this.isEmaillUnique = true;
          } else {
            this.isEmaillUnique = !res.exists;
          }
        });
    } else {
      this.isEmaillUnique = true;
    }
  }

  route(link?: string) {
    this.router.navigate([link]);
  }

  checkRules(role?: any) {
    //console.log('Role name ' + role);
    if (this.rules[role].rules.length !== 0) {
      this.rules[role].rules.forEach((el) => {
        this.groups.forEach((group) => {
          if (el.key === group.name) {
            group.checked = el.checked;
            group.disabled = el.disabled;
          }
        });
      });
    }
  }
  goToBack() {
    this.router.navigate(['pages/user-management/users']);
  }
}
