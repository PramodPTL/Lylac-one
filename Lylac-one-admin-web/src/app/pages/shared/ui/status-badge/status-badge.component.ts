import { Component, Input } from '@angular/core';

export type Tone = 'neutral' | 'success' | 'pending' | 'danger' | 'info';

/** A status as text on a colour. The text carries the meaning; the colour only helps to scan. */
@Component({
  selector: 'ngx-status-badge',
  template: `<span class="ly-badge" [ngClass]="'ly-badge-' + (tone || 'neutral')">{{ label }}</span>`,
  styleUrls: ['./status-badge.component.scss'],
  standalone: false,
})
export class StatusBadgeComponent {
  @Input() label: string;
  @Input() tone: Tone = 'neutral';
}
