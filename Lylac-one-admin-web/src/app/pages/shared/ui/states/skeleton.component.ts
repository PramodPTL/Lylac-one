import { Component, Input } from '@angular/core';

/** Grey bars in the place of content that is on its way. */
@Component({
  selector: 'ngx-skeleton',
  template: `
    <div class="ly-skeleton" role="status" [attr.aria-label]="'UI.LOADING' | translate">
      <span *ngFor="let bar of bars"></span>
    </div>
  `,
  styleUrls: ['./states.component.scss'],
  standalone: false,
})
export class SkeletonComponent {
  bars = [0, 1, 2];

  @Input() set rows(count: number) {
    this.bars = Array.from({ length: count }, (_, i) => i);
  }
}
