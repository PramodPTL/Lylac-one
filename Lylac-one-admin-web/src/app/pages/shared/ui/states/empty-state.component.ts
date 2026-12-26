import { Component, Input } from '@angular/core';

/** Shown when there is nothing to list. Put the one next action inside the element. */
@Component({
  selector: 'ngx-empty-state',
  template: `
    <div class="ly-state">
      <h2>{{ heading || ('UI.EMPTY' | translate) }}</h2>
      <p *ngIf="text">{{ text }}</p>
      <ng-content></ng-content>
    </div>
  `,
  styleUrls: ['./states.component.scss'],
  standalone: false,
})
export class EmptyStateComponent {
  @Input() heading: string;
  @Input() text: string;
}
