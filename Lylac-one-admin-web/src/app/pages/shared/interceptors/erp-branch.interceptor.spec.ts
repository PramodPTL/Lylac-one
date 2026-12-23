import { HttpHandler, HttpRequest } from '@angular/common/http';
import { of } from 'rxjs';

import { ERP_BRANCH_HEADER, ERP_BRANCH_KEY, ErpBranchInterceptor } from './erp-branch.interceptor';

describe('ErpBranchInterceptor', () => {
  let seen: HttpRequest<any>;
  const next: HttpHandler = { handle: (r: HttpRequest<any>) => {
 seen = r; return of(null);
} };

  afterEach(() => localStorage.removeItem(ERP_BRANCH_KEY));

  it('adds the chosen branch to ERP calls only', () => {
    localStorage.setItem(ERP_BRANCH_KEY, '42');
    new ErpBranchInterceptor().intercept(new HttpRequest('GET', 'http://x/api/v1/private/erp/context'), next);
    expect(seen.headers.get(ERP_BRANCH_HEADER)).toBe('42');
    new ErpBranchInterceptor().intercept(new HttpRequest('GET', 'http://x/api/v1/private/products'), next);
    expect(seen.headers.has(ERP_BRANCH_HEADER)).toBeFalse();
  });

  it('sends nothing when no branch is chosen', () => {
    new ErpBranchInterceptor().intercept(new HttpRequest('GET', 'http://x/api/v1/private/erp/context'), next);
    expect(seen.headers.has(ERP_BRANCH_HEADER)).toBeFalse();
  });
});
