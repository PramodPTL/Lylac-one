import { Component, EventEmitter, Input, Output } from '@angular/core';

/**
 * An on/off switch for a value the server keeps. It shows `checked` only: a press asks the parent for
 * the other value, and the switch moves when the parent has saved it.
 */
@Component({
  selector: 'ngx-switch',
  template: `
    <input type="checkbox" role="switch" [checked]="checked" [disabled]="busy" [attr.aria-label]="label"
      [attr.aria-busy]="busy" (change)="press($any($event.target))">
  `,
  styleUrls: ['./switch.component.scss'],
  standalone: false,
})
export class SwitchComponent {
  @Input() checked = false;
  @Input() busy = false;
  /** Already translated: names the thing and what is on. */
  @Input() label: string;
  @Output() toggled = new EventEmitter<boolean>();

  press(box: HTMLInputElement) {
    box.checked = this.checked;
    this.toggled.emit(!this.checked);
  }
}
