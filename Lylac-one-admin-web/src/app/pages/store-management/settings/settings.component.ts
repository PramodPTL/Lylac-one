import { Component } from '@angular/core';

import { SecurityService } from '../../shared/services/security.service';

interface SettingsCard {
  key: string;
  icon: string;
  link: any[];
}

/** The way to everything that is set up once and changed rarely. */
@Component({
  selector: 'ngx-settings',
  templateUrl: './settings.component.html',
  styleUrls: ['./settings.component.scss'],
  standalone: false,
})
export class SettingsComponent {
  readonly cards: SettingsCard[];

  constructor(security: SecurityService) {
    const admin = security.isAnAdmin();
    const store = localStorage.getItem('merchant');
    this.cards = [
      { key: 'STORE', icon: 'shopping-bag-outline', link: ['/pages/store-management/store'] },
      { key: 'DELIVERY', icon: 'car-outline', link: ['/pages/store-management/store-delivery', store] },
      // the API takes stock counts from admins and catalogue staff, not from store staff
      ...(admin ? [{ key: 'STOCK', icon: 'cube-outline', link: ['/pages/store-management/store-stock', store] }] : []),
      // being listed on Lylac-One's own pages is the owner's decision
      ...(admin ? [{ key: 'DIRECTORY', icon: 'globe-outline', link: ['/pages/store-management/store-directory', store] }] : []),
      { key: 'PAYMENT', icon: 'credit-card-outline', link: ['/pages/payment/methods'] },
      ...(admin ? [{ key: 'USERS', icon: 'people-outline', link: ['/pages/user-management/users'] }] : []),
      { key: 'PROFILE', icon: 'person-outline', link: ['/pages/user-management/profile'] },
    ];
  }
}
