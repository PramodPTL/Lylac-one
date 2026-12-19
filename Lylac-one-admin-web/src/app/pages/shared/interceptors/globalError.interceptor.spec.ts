import { HTTP_INTERCEPTORS, HttpClient, provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TranslateModule } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { environment } from '../../../../environments/environment';
import { AuthService } from '../../auth/services/auth.service';
import { GlobalHttpInterceptorService } from './globalError.interceptor';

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
    toastr = jasmine.createSpyObj('ToastrService', ['error']);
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
    fail(profile, 401); // the profile is a read, so it is tried once more

    expect(auth.logout).toHaveBeenCalledTimes(1);
  });

  it('tells the user when an action is forbidden', () => {
    http.delete(`${api}/v1/private/store/X`).subscribe(ignore);
    fail(`${api}/v1/private/store/X`, 403);

    expect(toastr.error).toHaveBeenCalled();
    expect(auth.logout).not.toHaveBeenCalled();
  });
});
