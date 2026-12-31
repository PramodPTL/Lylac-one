import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { SecurityService } from '../../shared/services/security.service';
import { StoreService } from '../services/store.service';

/**
 * Whether the pharmacy agreed to be listed on Lylac-One's own pages (brand site plan, module 6.1).
 * Off until an admin of the store turns it on, and taken off at once.
 */
@Component({
  selector: 'ngx-store-directory',
  templateUrl: './store-directory.component.html',
  styleUrls: ['./store-directory.component.scss'],
  standalone: false,
})
export class StoreDirectoryComponent implements OnInit {
  code: string;
  /** A platform admin comes from a store's page, everybody else from the settings. */
  back = { link: ['/pages/store-management/settings'], label: 'NAV.SETTINGS' };
  listing: { listed: boolean, since: string | null };
  loadFailed = false;
  saving = false;
  readonly facts = ['SHOWS', 'PRODUCTS', 'NEAR_ME'];

  constructor(
    private storeService: StoreService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private securityService: SecurityService,
    private activatedRoute: ActivatedRoute,
  ) {
  }

  ngOnInit() {
    this.code = this.activatedRoute.snapshot.paramMap.get('code');
    if (this.securityService.isSuperAdmin()) {
      this.back = { link: ['/pages/store-management/store', this.code], label: 'STORES.DETAILS' };
    }
    this.load();
  }

  load() {
    this.loadFailed = false;
    this.storeService.getDirectoryListing(this.code).subscribe({
      next: listing => this.listing = listing,
      error: () => this.loadFailed = true,
    });
  }

  change() {
    const listed = !this.listing.listed;
    this.saving = true;
    this.storeService.updateDirectoryListing(this.code, listed).subscribe({
      next: listing => {
        this.listing = listing;
        this.saving = false;
        this.toastr.success(this.translate.instant(listed ? 'STORE_DIRECTORY.NOW_LISTED' : 'STORE_DIRECTORY.NOW_UNLISTED'));
      },
      error: () => {
        this.saving = false;
        this.toastr.error(this.translate.instant('STORE_DIRECTORY.SAVE_FAILED'));
      },
    });
  }
}
