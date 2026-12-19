import { Injectable } from '@angular/core';
import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';

import { Observable, throwError } from 'rxjs';
import { catchError, retry } from 'rxjs/operators';
import { UserService } from '../services/user.service';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { AuthService } from '../../auth/services/auth.service';
import { Router } from '@angular/router';

@Injectable()
export class GlobalHttpInterceptorService implements HttpInterceptor {
  constructor(
    private toastr: ToastrService,
    private translate: TranslateService,
    private authService: AuthService,
    private router: Router,
    private userService: UserService,
  ) {
  }

  intercept(req: HttpRequest<any>, next: HttpHandler):
    Observable<HttpEvent<any>> {

    return next.handle(req).pipe(
      // only reads are repeated: retrying a write can create it twice
      retry(req.method === 'GET' ? 1 : 0),
      catchError((error) => {
        let errorMessage = '';
        console.log('In error ** ' + error.status);
        if (error.status == 0) {
          this.router.navigate(['errorPage']);
        }
        if (error.status === 404 && req.url.search(/login/gi) !== -1) {
        } else if (error.status !== 401) {
          if (error.error instanceof ErrorEvent) {
            // client-side error
            errorMessage = `${this.translate.instant('COMMON.ERROR')}: ${error.error.message}`;
          } else {
            // server-side error
            errorMessage = this.translate.instant('COMMON.ERROR_CODE') + `: ${error.status}\n
            ${this.translate.instant('COMMON.MESSAGE')}: ${error.message}`;
          }
          if (error.status !== 404) {
            // this.toastr.error(errorMessage, this.translate.instant('COMMON.ERROR'));
            if (error.status === 500)
              this.router.navigate(['/pages/error-500']);
          }
        } else if (error.status === 401) {
          this.handleUnauthorized(req);
        }
        if (error.status === 403) {
          this.toastr.error(this.translate.instant('COMMON.NOT_ALLOWED'));
        }
        return throwError(error);
      }),
    );
  }

  /**
   * The API answers 401 both for a dead session and for a signed-in admin who lacks the role for one
   * call. Ask for the own profile to tell them apart: it needs only a valid session.
   */
  private handleUnauthorized(req: HttpRequest<any>) {
    if (/\/v1\/private\/(login|user\/profile)/.test(req.url)) {
      this.authService.logout();
      return;
    }
    // a 401 on the profile call comes back through this interceptor and signs out above
    this.userService.getUserProfile().subscribe({ error: () => {} });
  }
}
