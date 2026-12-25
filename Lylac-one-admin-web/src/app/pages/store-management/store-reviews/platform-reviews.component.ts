import { Component } from '@angular/core';

/** Lylac-One's review moderation queue (storefront plan R4, §13): the reviews screen in platform mode. */
@Component({
  selector: 'ngx-platform-reviews',
  template: '<ngx-store-reviews [platform]="true"></ngx-store-reviews>',
  standalone: false,
})
export class PlatformReviewsComponent {}
