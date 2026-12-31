import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { filter, tap } from 'rxjs/operators';

import { environment } from '../../../../environments/environment';
import { UserService } from './user.service';

/** The signed-in user's store as the API returns it, loaded once for the header, dashboard and storefront pages. */
@Injectable({ providedIn: 'root' })
export class CurrentStoreService {
  private readonly loaded = new BehaviorSubject<any>(null);
  private code: string;

  constructor(private users: UserService) { }

  /** The store now and after every change; the first use loads it. */
  get store$(): Observable<any> {
    const code = localStorage.getItem('merchant');
    if (code && code !== this.code) {
      this.code = code;
      this.loaded.next(null);
      // the screen that needs the store reports its own failure; the header then shows no store
      this.refresh().subscribe({ error: () => this.code = undefined });
    }
    return this.loaded.pipe(filter(store => !!store));
  }

  /** Reads the store again, after a save. */
  refresh(): Observable<any> {
    return this.users.getMerchant(localStorage.getItem('merchant')).pipe(tap(store => this.loaded.next(store)));
  }

  /** After signing out: the next user, in the same store or another, reads it anew. */
  reset() {
    this.code = undefined;
    this.loaded.next(null);
  }

  /** The address customers open, or nothing when it is not known. */
  liveUrl(store: any): string {
    const base = (environment.storefrontUrl || '').replace(/\/+$/, '');
    const slug = store?.profile?.slug;
    return base && slug ? `${base}/${slug}` : '';
  }
}
