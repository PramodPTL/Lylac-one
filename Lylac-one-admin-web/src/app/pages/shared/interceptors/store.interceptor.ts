import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../../environments/environment';

/**
 * Sends the signed-in admin's store as `?store=` on API calls that do not name a store.
 * Without it the backend resolves the request to the DEFAULT store, refuses an admin of any other
 * store with 401, or answers with the DEFAULT store's data. A store named by the caller always wins.
 * The backend still authorizes the store on every request.
 */
@Injectable()
export class StoreInterceptor implements HttpInterceptor {
  intercept(request: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    const store = localStorage.getItem('merchant');
    const isApi = ['/v1/', '/v2/'].some((version) => request.url.startsWith(environment.apiUrl + version));
    const hasStore = request.params.has('store') || /[?&]store=/.test(request.url);

    if (isApi && !hasStore && store && store !== 'undefined' && store !== 'null') {
      request = request.clone({ params: request.params.set('store', store) });
    }
    return next.handle(request);
  }
}
