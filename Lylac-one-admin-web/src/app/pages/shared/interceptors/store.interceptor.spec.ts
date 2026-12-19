import { HTTP_INTERCEPTORS, HttpClient, provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../../environments/environment';
import { StoreInterceptor } from './store.interceptor';

describe('StoreInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        { provide: HTTP_INTERCEPTORS, useClass: StoreInterceptor, multi: true },
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    localStorage.setItem('merchant', 'STORE_A');
  });

  afterEach(() => {
    localStorage.removeItem('merchant');
    backend.verify();
  });

  const sent = (url: string) => backend.expectOne((r) => r.url.startsWith(url)).request;

  it('adds the signed-in store to v1 and v2 API calls that name none', () => {
    http.get(`${api}/v1/private/users/1`).subscribe();
    http.delete(`${api}/v2/private/product/1`).subscribe();

    expect(sent(`${api}/v1/private/users/1`).params.get('store')).toBe('STORE_A');
    expect(sent(`${api}/v2/private/product/1`).params.get('store')).toBe('STORE_A');
  });

  it('keeps a store named in the params or in the URL', () => {
    http.get(`${api}/v1/private/orders`, { params: { store: 'STORE_B' } }).subscribe();
    http.get(`${api}/v1/private/shipping/origin?store=STORE_B`).subscribe();

    expect(sent(`${api}/v1/private/orders`).params.get('store')).toBe('STORE_B');
    const inUrl = sent(`${api}/v1/private/shipping/origin`);
    expect(inUrl.params.has('store')).toBeFalse();
  });

  it('leaves other requests alone', () => {
    http.get('./assets/i18n/en.json').subscribe();

    expect(sent('./assets/i18n/en.json').params.has('store')).toBeFalse();
  });

  it('adds nothing when nobody is signed in', () => {
    localStorage.removeItem('merchant');
    http.get(`${api}/v1/country`).subscribe();

    expect(sent(`${api}/v1/country`).params.has('store')).toBeFalse();
  });
});
