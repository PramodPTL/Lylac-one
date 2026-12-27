/**
 * @license
 * Copyright Akveo. All Rights Reserved.
 * Licensed under the MIT License. See License.txt in the project root for license information.
 */
import { Component, OnInit } from '@angular/core';

import { TranslateService } from '@ngx-translate/core';
import { environment } from '../environments/environment';
import { ConfigService } from './pages/shared/services/config.service';

@Component({
    selector: 'ngx-app',
    template: '<div><router-outlet></router-outlet></div>',
    standalone: false,
})
export class AppComponent implements OnInit {

  constructor(
    private translate: TranslateService,
    public configService: ConfigService,
  ) {
    this.configService.getListOfSystemSupportedLanguages();
    if (!localStorage.getItem('lang')) {
      localStorage.setItem('lang', environment.client.language.default);
    }
    // screen readers choose their voice by it
    translate.onLangChange.subscribe(({ lang }) => document.documentElement.lang = lang);
    translate.addLangs([...environment.client.language.array]);
    translate.setDefaultLang(localStorage.getItem('lang'));
    translate.use(localStorage.getItem('lang'));
  }

  ngOnInit(): void {
  }
}
