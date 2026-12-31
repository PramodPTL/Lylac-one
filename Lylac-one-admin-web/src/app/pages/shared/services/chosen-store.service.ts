import { Injectable } from '@angular/core';
import { ParamMap } from '@angular/router';

import { heldRoles } from '../utils/held-roles';

const KEY = 'chosenStore';

/**
 * The store whose orders, products, categories, customers and users the platform admin looks at. A
 * choice made in one list holds for the others until they sign out or close the tab. Everybody else
 * works in their own store; the API checks that on every request.
 */
@Injectable({ providedIn: 'root' })
export class ChosenStoreService {
  /** The store in the address (and remembers it), else the last chosen one, else one's own. */
  of(params: ParamMap): string {
    const own = localStorage.getItem('merchant');
    if (!heldRoles().isSuperadmin) {
      return own;
    }
    const asked = params.get('store');
    if (asked) {
      sessionStorage.setItem(KEY, asked);
    }
    return asked || sessionStorage.getItem(KEY) || own;
  }

  /** After signing out, or when that store was deleted. */
  forget(code?: string) {
    if (!code || sessionStorage.getItem(KEY) === code) {
      sessionStorage.removeItem(KEY);
    }
  }
}
