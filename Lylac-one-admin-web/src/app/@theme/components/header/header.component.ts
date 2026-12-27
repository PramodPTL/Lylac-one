import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';

import { NbMenuService, NbSidebarService } from '@nebular/theme';
import { LayoutService } from '../../../@core/utils';
import { AuthService } from '../../../pages/auth/services/auth.service';
import { UserService } from '../../../pages/shared/services/user.service';
import { CurrentStoreService } from '../../../pages/shared/services/current-store.service';
import { CommandPaletteService } from '../../../pages/shared/services/command-palette.service';
import { ErpService } from '../../../pages/erp/services/erp.service';
import { SecurityService } from '../../../pages/shared/services/security.service';
import { ERP_TAB, STORE_TAB, WorkspaceService } from '../../../pages/shared/services/workspace.service';
import { StoreStatus, storeStatus } from '../../../pages/shared/utils/store-status';
import { environment } from '../../../../environments/environment';
import { TranslateService } from '@ngx-translate/core';

@Component({
    selector: 'ngx-header',
    styleUrls: ['./header.component.scss'],
    templateUrl: './header.component.html',
    standalone: false,
})
export class HeaderComponent implements OnInit {

  readonly isSuperAdmin = !!this.security.isSuperAdmin();
  readonly store$ = this.currentStore.store$;
  readonly erpTab = ERP_TAB;
  readonly storeTab = STORE_TAB;

  user = '';
  language: string;

  userMenu = [
    { title: 'HEADER.PROFILE', tag: 'profile' },
    { title: 'HEADER.LOGOUT', tag: 'logout' },
  ];
  localedMenu = [...this.userMenu];

  languages = [];

  langMap = {};

  constructor(private sidebarService: NbSidebarService,
              private menuService: NbMenuService,
              private userService: UserService,
              private layoutService: LayoutService,
              private authService: AuthService,
              private router: Router,
              private translate: TranslateService,
              private security: SecurityService,
              private currentStore: CurrentStoreService,
              public palette: CommandPaletteService,
              public workspace: WorkspaceService,
              public erp: ErpService) {

    this.getLanguageArray();
    menuService.onItemClick().subscribe((el) => {
      if (el.item['tag'] === 'logout') {
        this.authService.logout();
        this.router.navigate(['auth']);
      }
      if (el.item['tag'] === 'profile') {
        this.router.navigate(['pages/user-management/profile']);
      }
      // language events
      if (el.tag === 'language') {
        const lang = el.item.title;
        const langCode = this.langMap[el.item.title];
        this.setLanguage(langCode);
      }
    });
    this.localedMenu = [...this.localedMenu];
    this.translate.onLangChange.subscribe((lang) => {
      this.localedMenu = this.translateMenu(this.localedMenu);
    });
  }

  ngOnInit() {
    this.localedMenu = this.translateMenu(this.localedMenu);
    this.userService.getUserProfile()
      .subscribe((user: any) => {
        this.user = user.firstName + ' ' + user.lastName;
        this.setLanguage(localStorage.getItem('lang'));
      });
  }

  status(store: any): StoreStatus {
    return storeStatus(store.profile);
  }

  liveUrl(store: any): string {
    return this.currentStore.liveUrl(store);
  }

  translateMenu(array) {
    return array.map((el, index) => ({
      ...el,
      title: this.translate.instant(this.userMenu[index].title),
    }));
  }

  translateLang(key) {
    const translated =  this.translate.instant('LANG.' + key);
    return translated;
  }

  getLanguageArray() {
    environment.client.language.array.forEach(lg => {
      this.langMap[this.translateLang(lg)] = lg;
      this.languages = [...this.languages, {title: this.translateLang(lg)}];
    });
  }

  setLanguage(lang) {
    localStorage.setItem('lang', lang);
    this.translate.setDefaultLang(lang);
    this.translate.use(lang);
    this.language = lang;
  }

  toggleSidebar() {
    this.sidebarService.toggle(true, 'menu-sidebar');
    this.layoutService.changeLayoutSize();
  }
}
