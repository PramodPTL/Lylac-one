import { Injectable } from '@angular/core';
import {
  HttpContextToken, HttpErrorResponse, HttpEvent, HttpHandler, HttpInterceptor, HttpRequest,
} from '@angular/common/http';

import { Observable, of, throwError } from 'rxjs';
import { catchError, retry } from 'rxjs/operators';
import { UserService } from '../services/user.service';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { AuthService } from '../../auth/services/auth.service';

/** The longest server message shown to the user; anything longer is not written for people. */
const MAX_SERVER_MESSAGE = 300;

/** Answers that asking again does not change. */
const FINAL_ANSWERS = [401, 403, 404];

/** Set on a call whose failure the screen shows itself: no message pops up. A 401 is still handled here. */
export const SHOWS_OWN_ERROR = new HttpContextToken<boolean>(() => false);

@Injectable()
export class GlobalHttpInterceptorService implements HttpInterceptor {
  constructor(
    private toastr: ToastrService,
    private translate: TranslateService,
    private authService: AuthService,
    private userService: UserService,
  ) {
  }

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    return next.handle(req).pipe(
      // only reads are repeated: retrying a write can create it twice
      retry({
        count: req.method === 'GET' ? 1 : 0,
        delay: (error: HttpErrorResponse) => FINAL_ANSWERS.includes(error.status) ? throwError(() => error) : of(null),
      }),
      // A failed call never leaves the current screen: the user would lose what they were doing.
      // Only the start-up connection check (pages.component) may show the full error page.
      catchError((error: HttpErrorResponse) => {
        if (error.status === 401) {
          this.handleUnauthorized(req);
        } else if (req.context.get(SHOWS_OWN_ERROR)) {
          return throwError(() => error);
        } else if (error.status === 403) {
          this.toastr.error(this.translate.instant('COMMON.NOT_ALLOWED'));
        } else if (this.shouldReport(req, error)) {
          this.report(error);
        }
        return throwError(() => error);
      }),
    );
  }

  private shouldReport(req: HttpRequest<any>, error: HttpErrorResponse): boolean {
    // the connection check reports for itself, and the sign-in screen shows its own message
    if (/\/actuator\/health|\/v1\/private\/login/.test(req.url)) {
      return false;
    }
    // "not found" on a read is often a normal answer (nothing saved yet)
    return !(req.method === 'GET' && error.status === 404);
  }

  /**
   * Shows one message for a failed call, unless the screen that made the call shows its own:
   * its error handler runs right after this interceptor, so wait and look.
   */
  private report(error: HttpErrorResponse) {
    const before = this.shown();
    setTimeout(() => {
      if (this.shown() === before) {
        this.toastr.error(this.messageFor(error));
      }
    });
  }

  private shown(): number {
    return this.toastr.toasts ? this.toastr.toasts.length : 0;
  }

  private messageFor(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return this.translate.instant('COMMON.NETWORK_ERROR');
    }
    // server errors can carry internal details, so only rejected requests are quoted
    const message = error.status < 500 ? error.error?.message : null;
    if (typeof message === 'string' && message.trim() && message.length <= MAX_SERVER_MESSAGE) {
      return message;
    }
    return this.translate.instant(this.fallbackKey(error.status));
  }

  private fallbackKey(status: number): string {
    switch (status) {
      case 404: return 'COMMON.NOT_FOUND';
      case 409: return 'COMMON.CONFLICT';
      default: return status < 500 ? 'COMMON.REQUEST_REJECTED' : 'COMMON.SERVER_ERROR';
    }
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
