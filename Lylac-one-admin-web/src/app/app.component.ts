/**
 * @license
 * Copyright Akveo. All Rights Reserved.
 * Licensed under the MIT License. See License.txt in the project root for license information.
 */
import { Component, OnInit } from '@angular/core';

import { TranslateService } from '@ngx-translate/core';
import { environment } from '../environments/environment';
import { screenLanguage } from './pages/shared/utils/languages';
import { ConfigService } from './pages/shared/services/config.service';
import { ThemeService } from './pages/shared/services/theme.service';

@Component({
    selector: 'ngx-app',
    template: '<div><router-outlet></router-outlet></div>',
    standalone: false,
})
export class AppComponent implements OnInit {

  constructor(
    private translate: TranslateService,
    public configService: ConfigService,
    // made here, so that a saved theme that no longer exists gives way to the light one
    private theme: ThemeService,
  ) {
    this.configService.getListOfSystemSupportedLanguages();
    // a saved language that is no longer offered gives way to the default one
    const language = screenLanguage();
    localStorage.setItem('lang', language);
    // screen readers choose their voice by it
    translate.onLangChange.subscribe(({ lang }) => document.documentElement.lang = lang);
    translate.addLangs([...environment.client.language.array]);
    // a text that has no translation yet shows in English
    translate.setDefaultLang('en');
    translate.use(language);
  }

  ngOnInit(): void {
  }
}
