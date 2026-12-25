import { Component, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { CrudService } from '../../shared/services/crud.service';
import { StorageService } from '../../shared/services/storage.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { StoreService } from '../services/store.service';
import { ActivitySection, SavedSection, clickRate, sectionLabel, sortSections } from './activity-view';

/**
 * A pharmacy's storefront activity (storefront plan R6, §16.3): which home page sections were seen
 * and clicked, which products were viewed and added, and what was searched. Counters only, with no
 * person behind them; shown only while the analytics switch is on (ADR 0044).
 */
@Component({
  selector: 'ngx-store-activity',
  templateUrl: './store-activity.component.html',
  styleUrls: ['./store-activity.component.scss'],
  standalone: false,
})
export class StoreActivityComponent implements OnInit {
  enabled = false;
  loading = true;
  loadFailed = false;
  days = 7;
  activity: any = null;
  saved: SavedSection[] = [];
  clickRate = clickRate;

  constructor(
    private crud: CrudService,
    private features: StorefrontFeaturesService,
    private storeService: StoreService,
    private storage: StorageService,
    private translate: TranslateService,
  ) {}

  get sections(): ActivitySection[] {
    return sortSections(this.activity?.sections || []);
  }

  ngOnInit() {
    this.features.isOn('analytics').subscribe(on => {
      this.enabled = on;
      if (on) {
        this.load();
        const code = this.storage.getMerchant();
        if (code) {
          this.storeService.getStorefrontSettings(code).subscribe({
            next: settings => this.saved = settings?.homepageSections || [],
            error: () => this.saved = [],
          });
        }
      } else {
        this.loading = false;
      }
    });
  }

  load() {
    this.loading = true;
    this.loadFailed = false;
    this.crud.get('/v1/private/activity', { days: this.days }).subscribe(res => {
      this.activity = res;
      this.loading = false;
    }, () => {
      this.loadFailed = true;
      this.loading = false;
    });
  }

  label(key: string): string {
    return sectionLabel(key, this.saved, type => {
      const translated = this.translate.instant('STOREFRONT.TYPE_' + type);
      return translated && translated !== 'STOREFRONT.TYPE_' + type ? translated : type;
    });
  }
}
