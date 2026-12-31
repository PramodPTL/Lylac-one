import {
  HTTP_INTERCEPTORS, HttpClient, HttpContext, provideHttpClient, withInterceptorsFromDi,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { TranslateModule } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { environment } from '../../../../environments/environment';
import { AuthService } from '../../auth/services/auth.service';
import { GlobalHttpInterceptorService, SHOWS_OWN_ERROR } from './globalError.interceptor';

describe('GlobalHttpInterceptorService', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: jasmine.SpyObj<AuthService>;
  let toastr: jasmine.SpyObj<ToastrService>;
  const api = environment.apiUrl;
  const profile = `${api}/v1/private/user/profile`;
  const ignore = { error: () => {} };

  beforeEach(() => {
    auth = jasmine.createSpyObj('AuthService', ['logout']);
    toastr = jasmine.createSpyObj('ToastrService', ['error'], { toasts: [] });
    TestBed.configureTestingModule({
      imports: [TranslateModule.forRoot()],
      providers: [
        { provide: HTTP_INTERCEPTORS, useClass: GlobalHttpInterceptorService, multi: true },
        { provide: AuthService, useValue: auth },
        { provide: ToastrService, useValue: toastr },
        provideRouter([]),
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  const fail = (url: string, status: number) =>
    backend.expectOne(url).flush({}, { status, statusText: 'error' });

  it('does not repeat a failed write', () => {
    http.post(`${api}/v1/private/category`, {}).subscribe(ignore);
    fail(`${api}/v1/private/category`, 400);
    // verify() in afterEach fails if a second POST was sent
    expect(auth.logout).not.toHaveBeenCalled();
  });

  it('repeats a failed read once', () => {
    http.get(`${api}/v1/country`).subscribe(ignore);
    fail(`${api}/v1/country`, 400);
    fail(`${api}/v1/country`, 400);
    expect(auth.logout).not.toHaveBeenCalled();
  });

  it('does not repeat a read whose answer would be the same', () => {
    for (const status of [401, 403, 404]) {
      http.get(`${api}/v1/private/orders`).subscribe(ignore);
      fail(`${api}/v1/private/orders`, status);
      backend.expectNone(`${api}/v1/private/orders`);
    }
    backend.expectOne(profile).flush({});
  });

  it('keeps the session when only that call is refused', () => {
    http.put(`${api}/v1/private/store/X`, {}).subscribe(ignore);
    fail(`${api}/v1/private/store/X`, 401);
    backend.expectOne(profile).flush({});

    expect(auth.logout).not.toHaveBeenCalled();
  });

  it('signs out when the profile is refused too', () => {
    http.put(`${api}/v1/private/store/X`, {}).subscribe(ignore);
    fail(`${api}/v1/private/store/X`, 401);
    fail(profile, 401);

    expect(auth.logout).toHaveBeenCalledTimes(1);
  });

  it('tells the user when an action is forbidden', () => {
    http.delete(`${api}/v1/private/store/X`).subscribe(ignore);
    fail(`${api}/v1/private/store/X`, 403);

    expect(toastr.error).toHaveBeenCalled();
    expect(auth.logout).not.toHaveBeenCalled();
  });

  const failWith = (url: string, status: number, body: object = {}) =>
    backend.expectOne(url).flush(body, { status, statusText: 'error' });
  const settle = () => new Promise(resolve => setTimeout(resolve, 5));

  it('shows the server message when a write is rejected', async () => {
    http.post(`${api}/v1/private/category`, {}).subscribe(ignore);
    failWith(`${api}/v1/private/category`, 409, { message: 'Code already used' });
    await settle();

    expect(toastr.error).toHaveBeenCalledOnceWith('Code already used');
  });

  it('does not quote a server error to the user', async () => {
    http.put(`${api}/v1/private/category/1`, {}).subscribe(ignore);
    failWith(`${api}/v1/private/category/1`, 500, { message: 'NullPointerException at Foo' });
    await settle();

    expect(toastr.error).toHaveBeenCalledOnceWith('COMMON.SERVER_ERROR');
  });

  it('stays on the page and reports an unreachable server', async () => {
    const router = TestBed.inject(Router);
    spyOn(router, 'navigate');
    http.post(`${api}/v1/private/category`, {}).subscribe(ignore);
    backend.expectOne(`${api}/v1/private/category`).error(new ProgressEvent('error'), { status: 0 });
    await settle();

    expect(router.navigate).not.toHaveBeenCalled();
    expect(toastr.error).toHaveBeenCalledOnceWith('COMMON.NETWORK_ERROR');
  });

  it('adds no second message when the screen shows its own', async () => {
    http.post(`${api}/v1/private/category`, {}).subscribe({
      error: () => (toastr.toasts as unknown[]).push({}),
    });
    failWith(`${api}/v1/private/category`, 400);
    await settle();

    expect(toastr.error).not.toHaveBeenCalled();
  });

  it('keeps quiet when a read finds nothing', async () => {
    http.get(`${api}/v1/private/content/boxes/X`).subscribe(ignore);
    failWith(`${api}/v1/private/content/boxes/X`, 404);
    await settle();

    expect(toastr.error).not.toHaveBeenCalled();
  });

  it('says nothing about a call whose screen shows its own message, but still checks the session', async () => {
    const context = new HttpContext().set(SHOWS_OWN_ERROR, true);
    // a server error is tried once more
    for (const [status, asked] of [[403, 1], [500, 2]]) {
      http.get(`${api}/v1/country`, { context }).subscribe(ignore);
      for (let i = 0; i < asked; i++) {
        failWith(`${api}/v1/country`, status);
      }
      await settle();
    }
    expect(toastr.error).not.toHaveBeenCalled();

    http.post(`${api}/v1/private/category`, {}, { context }).subscribe(ignore);
    failWith(`${api}/v1/private/category`, 401);
    backend.expectOne(profile).flush({});
  });
});
