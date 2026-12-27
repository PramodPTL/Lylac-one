import { Injectable } from '@angular/core';

import { UserService } from './user.service';
import { textLanguage } from '../utils/languages';

@Injectable({
  providedIn: 'root',
})
export class StorageService {

  constructor(
    private userService: UserService,
  ) {
  }

  getUserId() {
    let userId = localStorage.getItem('userId');
    if (!userId) {
      this.userService.getUserProfile()
        .subscribe(res => {
          userId = res.id;
          localStorage.setItem('userId', userId);
        });
    }
    return userId;
  }

  getMerchant() {
    let merchant = localStorage.getItem('merchant');
    if (!merchant) {
      this.userService.getUser(this.getUserId())
        .subscribe(user => {
          merchant = user.merchant;
          localStorage.setItem('merchant', merchant);
        });
    }
    return merchant;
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
    return JSON.parse(localStorage.getItem('roles'));
  }

}
