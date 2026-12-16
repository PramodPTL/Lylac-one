import { Component, OnDestroy, OnInit } from '@angular/core';
import { forkJoin, Subscription } from 'rxjs';

import { Location } from '@angular/common';
import { UntypedFormBuilder, FormGroup, Validators, ValidationErrors } from '@angular/forms';
import { AuthService } from '../services/auth.service';
import { Router } from '@angular/router';
// import { TokenService } from '../services/token.service';
// import { UserService } from '../../shared/services/user.service';
// import { delay } from 'rxjs/operators';
import { TranslateService } from '@ngx-translate/core';
import { ConfigService } from '../../shared/services/config.service';
import { ToastrService } from 'ngx-toastr';

type AvailabilityStatus = 'idle' | 'checking' | 'available' | 'taken' | 'error';

@Component({
    selector: 'ngx-register',
    templateUrl: './register.component.html',
    styleUrls: ['./register.component.scss'],
    standalone: false,
})
export class RegisterComponent implements OnInit, OnDestroy {
  private static readonly EMAIL_PATTERN = /^[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]{2,}[.][a-zA-Z0-9-.]{2,}/;
  showPass = 0;
  codeStatus: AvailabilityStatus = 'idle';
  emailStatus: AvailabilityStatus = 'idle';
  private codeSub: Subscription;
  private emailSub: Subscription;
  errorMessage: string = '';
  successMessage: string = '';
  user = {
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    repeatPassword: '',
    name: '',
    code: '',
    address: '',
    city: '',
    postalCode: '',
    country: '',
    state: '',
  };
  countries: Array<any> = [];
  provinces: Array<any> = [];
  constructor(
    private fb: UntypedFormBuilder,
    private authService: AuthService,
    private router: Router,
    // private tokenService: TokenService,
    // private userService: UserService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private configService: ConfigService,
    private location: Location,
  ) {
    this.configService.getListOfCountries()
      .subscribe(data => {
        this.countries = data;
      }, error => {

      });
  }
  countryIsSelected(code) {
    this.provinces = [];
    // this.stateProvince.disable();
    this.configService.getListOfZonesProvincesByCountry(code)
      .subscribe(provinces => {
        this.provinces = [...provinces];
      }, error1 => {
        this.toastr.success(this.translate.instant('STORE_FORM.ERROR_STATE_PROVINCE'));
      });
  }
  ngOnInit() {


  }
  // Availability checks run on blur. 'error' (network/server failure) is never treated as available.
  checkCode(event?) {
    this.codeSub?.unsubscribe();
    const code = (this.user.code || '').trim();
    if (!code) {
      this.codeStatus = 'idle';
      return;
    }
    this.codeStatus = 'checking';
    this.codeSub = this.authService.checkIfStoreExist(code)
      .subscribe(res => {
        this.codeStatus = res.exists ? 'taken' : 'available';
      }, () => {
        this.codeStatus = 'error';
      });
  }

  checkEmail(event?) {
    this.emailSub?.unsubscribe();
    const email = (this.user.email || '').trim().toLowerCase();
    if (!email || !RegisterComponent.EMAIL_PATTERN.test(email)) {
      this.emailStatus = 'idle'; // format errors are shown by the field validation
      return;
    }
    this.emailStatus = 'checking';
    this.emailSub = this.authService.checkIfEmailExist(email)
      .subscribe(res => {
        this.emailStatus = res.exists ? 'taken' : 'available';
      }, () => {
        this.emailStatus = 'error';
      });
  }

  onCodeChange() {
    this.codeSub?.unsubscribe();
    this.codeStatus = 'idle';
  }

  onEmailChange() {
    this.emailSub?.unsubscribe();
    this.emailStatus = 'idle';
  }

  get isCodeUnique(): boolean {
    return this.codeStatus === 'taken';
  }

  get isEmailTaken(): boolean {
    return this.emailStatus === 'taken';
  }

  get isChecking(): boolean {
    return this.codeStatus === 'checking' || this.emailStatus === 'checking';
  }

  ngOnDestroy() {
    this.codeSub?.unsubscribe();
    this.emailSub?.unsubscribe();
  }
  passwordType() {
    return this.showPass;
  }

  showPassword() {
    if (this.showPass == 0) {
      this.showPass = 1;
    } else {
      this.showPass = 0;
    }
  }

  onRegister() {
    if (this.isChecking || this.isCodeUnique || this.isEmailTaken) {
      return;
    }
    if (this.codeStatus === 'available' && this.emailStatus === 'available') {
      this.submitRegistration();
      return;
    }
    // A check was skipped or failed: verify now, and register only when both are confirmed available.
    this.codeStatus = 'checking';
    this.emailStatus = 'checking';
    forkJoin({
      code: this.authService.checkIfStoreExist((this.user.code || '').trim()),
      email: this.authService.checkIfEmailExist((this.user.email || '').trim().toLowerCase()),
    }).subscribe(res => {
      this.codeStatus = res.code.exists ? 'taken' : 'available';
      this.emailStatus = res.email.exists ? 'taken' : 'available';
      if (this.codeStatus === 'available' && this.emailStatus === 'available') {
        this.submitRegistration();
      }
    }, () => {
      this.codeStatus = 'error';
      this.emailStatus = 'error';
    });
  }

  private submitRegistration() {
    let param = {
      'address': this.user.address,
      'city': this.user.city,
      'code': this.user.code,
      'country': this.user.country,
      'email': this.user.email.trim().toLowerCase(),
      'firstName': this.user.firstName,
      'lastName': this.user.lastName,
      'name': this.user.name,
      'password': this.user.password,
      'postalCode': this.user.postalCode,
      'repeatPassword': this.user.repeatPassword,
      'stateProvince': this.user.state,
      'url': window.location.origin + this.location.prepareExternalUrl('/'),

    };
    this.authService.register(param)
      .subscribe(res => {
        this.codeStatus = 'idle';
        this.emailStatus = 'idle';
        this.errorMessage = '';
        // Go to the login page; a toast keeps the confirmation visible after the route change.
        this.toastr.success('Your account is created successfully and email has been sent to ' + this.user.email + ' with details on completing the new store signup');
        this.onClickLogin();
      }, err => {
        console.log(err);
        if (err.status === 0) {
          this.errorMessage = this.translate.instant('COMMON.INTERNAL_SERVER_ERROR');
        } else {
          this.errorMessage = err.error.message;
        }

      });
  }
  onClickLogin() {
    this.router.navigate(['auth']);
  }

}
