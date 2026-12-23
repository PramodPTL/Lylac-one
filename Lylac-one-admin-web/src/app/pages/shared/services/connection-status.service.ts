import { Injectable } from '@angular/core';
import { Observable, of, timer } from 'rxjs';
import { Health } from '../../../@core/data/health';
import { catchError, switchMap } from 'rxjs/operators';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

@Injectable({
    providedIn: 'root',
})
export class ConnectionStatusService {
    url = environment.apiUrl;
    constructor(private http: HttpClient) {

    }

    getStatusConnection(): Observable<Health> {
        const url = this.url.substring(0, this.url.length - 3);
        return timer(0, 30000)
            .pipe(
                // a failed check is an answer too: it must not end the polling
                switchMap(_ => this.http.get<Health>(`${url}actuator/health/liveness`).pipe(
                    catchError(() => of({ status: 'DOWN' } as Health)),
                )),
            );
    }
}
