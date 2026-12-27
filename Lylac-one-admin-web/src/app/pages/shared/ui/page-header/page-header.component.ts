import { Component, Input, OnChanges, OnDestroy } from '@angular/core';
import { Title } from '@angular/platform-browser';

const APP = 'Lylac-One admin';

/** Title row of a screen, and the name of the browser tab. Buttons go inside the element and sit on the right. */
@Component({
  selector: 'ngx-page-header',
  template: `
    <div class="ly-page-header">
      <div class="ly-page-header-text">
        <a *ngIf="backLink" class="ly-back" [routerLink]="backLink" [queryParams]="backParams">
          <nb-icon icon="arrow-back-outline"></nb-icon>{{ backLabel }}
        </a>
        <h1>{{ heading }} <ng-content select="[beside]"></ng-content></h1>
        <p *ngIf="text">{{ text }}</p>
      </div>
      <div class="ly-page-header-actions"><ng-content></ng-content></div>
    </div>
  `,
  styleUrls: ['./page-header.component.scss'],
  standalone: false,
})
export class PageHeaderComponent implements OnChanges, OnDestroy {
  @Input() heading: string;
  @Input() text: string;
  /** Nested pages only: where "back" goes. */
  @Input() backLink: string | any[];
  @Input() backParams: Record<string, any> | null;
  @Input() backLabel: string;

  constructor(private title: Title) { }

  ngOnChanges() {
    this.title.setTitle(this.heading ? `${this.heading} - ${APP}` : APP);
  }

  /** The next screen may be an older one that sets no title. */
  ngOnDestroy() {
    this.title.setTitle(APP);
  }
}
