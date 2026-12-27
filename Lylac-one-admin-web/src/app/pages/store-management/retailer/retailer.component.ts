import { Component, OnInit } from '@angular/core';

import { StoreService } from '../services/store.service';

@Component({
  selector: 'ngx-retailer',
  template: `
    <ngx-page-header [heading]="'STORE.RETAILER_INFORMATION' | translate" [text]="'STORE.INFORMATION_TEXT' | translate">
    </ngx-page-header>
    <ngx-error-state *ngIf="failed" (retry)="load()"></ngx-error-state>
    <ngx-skeleton *ngIf="loading && !store" [rows]="8"></ngx-skeleton>
    <ngx-store-form *ngIf="store" [store]="store" kind="RETAILER" (saved)="load()"></ngx-store-form>
  `,
  standalone: false,
})
export class RetailerComponent implements OnInit {
  store: any;
  loading = false;
  failed = false;

  constructor(private storeService: StoreService) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.storeService.getStore(localStorage.getItem('merchant')).subscribe({
      next: store => {
        this.store = store;
        this.loading = false;
      },
      error: () => {
        this.failed = !this.store;
        this.loading = false;
      },
    });
  }
}
