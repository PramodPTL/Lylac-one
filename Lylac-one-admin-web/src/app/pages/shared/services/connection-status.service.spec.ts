import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';

import { environment } from '../../../../environments/environment';
import { ConnectionStatusService } from './connection-status.service';

describe('ConnectionStatusService', () => {
  const url = `${environment.apiUrl.replace(/api$/, '')}actuator/health/liveness`;
  let service: ConnectionStatusService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HttpClientTestingModule], providers: [ConnectionStatusService] });
    service = TestBed.inject(ConnectionStatusService);
    http = TestBed.inject(HttpTestingController);
  });

  // the API hides health components, so only the health groups answer
  it('asks for liveness and keeps polling after a failure', fakeAsync(() => {
    const seen: string[] = [];
    const subscription = service.getStatusConnection().subscribe(health => seen.push(health.status));
    tick(0);
    http.expectOne(url).error(new ProgressEvent('offline'));
    tick(30000);
    http.expectOne(url).flush({ status: 'UP' });
    expect(seen).toEqual(['DOWN', 'UP']);
    subscription.unsubscribe();
  }));
});
