import { Injectable } from '@angular/core';

import { heldRoles } from '../utils/held-roles';
import { textLanguage } from '../utils/languages';

@Injectable({
  providedIn: 'root',
})
export class StorageService {

  /** Kept at sign-in, as is the store. */
  getUserId() {
    return localStorage.getItem('userId');
  }

  getMerchant() {
    return localStorage.getItem('merchant');
  }

  getMerchantName() {
    return localStorage.getItem('merchant');
  }

  getMerchantCountry() {
    return localStorage.getItem('defaultCountry');
  }

  /** The language of the shops' texts, for the API; the screens can be in another one. */
  getLanguage() {
    return textLanguage();
  }

  getUserRoles() {
    return heldRoles();
  }

}
