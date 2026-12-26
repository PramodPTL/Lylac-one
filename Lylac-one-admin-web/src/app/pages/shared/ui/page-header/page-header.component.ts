import { Component, Input } from '@angular/core';

/** Title row of a screen. Buttons go inside the element and sit on the right. */
@Component({
  selector: 'ngx-page-header',
  template: `
    <header class="ly-page-header">
      <div class="ly-page-header-text">
        <a *ngIf="backLink" class="ly-back" [routerLink]="backLink" [queryParams]="backParams">
          <nb-icon icon="arrow-back-outline"></nb-icon>{{ backLabel }}
        </a>
        <h1>{{ heading }} <ng-content select="[beside]"></ng-content></h1>
        <p *ngIf="text">{{ text }}</p>
      </div>
      <div class="ly-page-header-actions"><ng-content></ng-content></div>
    </header>
  `,
  styleUrls: ['./page-header.component.scss'],
  standalone: false,
})
export class PageHeaderComponent {
  @Input() heading: string;
  @Input() text: string;
  /** Nested pages only: where "back" goes. */
  @Input() backLink: string | any[];
  @Input() backParams: Record<string, any> | null;
  @Input() backLabel: string;
}
