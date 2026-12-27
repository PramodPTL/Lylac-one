import { Component, Input } from '@angular/core';

/** One number with its label; with a link the whole card opens the matching list. */
@Component({
  selector: 'ngx-stat-card',
  template: `
    <a *ngIf="link; else plain" class="ly-stat ly-stat-link" [routerLink]="link" [queryParams]="queryParams">
      <ng-container *ngTemplateOutlet="body"></ng-container>
    </a>
    <ng-template #plain>
      <div class="ly-stat"><ng-container *ngTemplateOutlet="body"></ng-container></div>
    </ng-template>
    <ng-template #body>
      <span class="ly-stat-label">{{ label }}</span>
      <ngx-skeleton *ngIf="loading; else ready" [rows]="1"></ngx-skeleton>
      <ng-template #ready>
        <span class="ly-stat-value">{{ value ?? '–' }}</span>
        <span *ngIf="hint" class="ly-stat-hint">{{ hint }}</span>
      </ng-template>
    </ng-template>
  `,
  styleUrls: ['./stat-card.component.scss'],
  standalone: false,
})
export class StatCardComponent {
  @Input() label: string;
  @Input() value: string | number;
  @Input() hint: string;
  @Input() loading = false;
  @Input() link: string | any[];
  @Input() queryParams: Record<string, any>;
}
