import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';
import { catchError, map, shareReplay } from 'rxjs/operators';
import { CrudService } from './crud.service';
import { ALL_OFF, StorefrontFeatures, toFeatures } from './storefront-features';


@Injectable({ providedIn: 'root' })
export class StorefrontFeaturesService {
  private features$: Observable<StorefrontFeatures>;

  constructor(private crud: CrudService) {}

  features(): Observable<StorefrontFeatures> {
    if (!this.features$) {
      this.features$ = this.crud.get('/v1/storefront/features').pipe(
        map(toFeatures),
        catchError(() => of(ALL_OFF)),
        shareReplay(1),
      );
    }
    return this.features$;
  }

  isOn(feature: keyof StorefrontFeatures): Observable<boolean> {
    return this.features().pipe(map(f => f[feature]));
  }
}
