import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

/** Header the backend reads to pick the ERP branch (v2, ADR 0027). */
export const ERP_BRANCH_HEADER = 'X-Lylac-Branch';
export const ERP_BRANCH_KEY = 'erpBranch';

/**
 * Sends the branch chosen in the ERP workspace on ERP API calls. The backend still checks that the
 * signed-in user may act in that branch and answers 404 otherwise.
 */
@Injectable()
export class ErpBranchInterceptor implements HttpInterceptor {
  intercept(request: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    const branch = localStorage.getItem(ERP_BRANCH_KEY);
    if (request.url.includes('/private/erp/') && branch && !request.headers.has(ERP_BRANCH_HEADER)) {
      request = request.clone({ headers: request.headers.set(ERP_BRANCH_HEADER, branch) });
    }
    return next.handle(request);
  }
}
