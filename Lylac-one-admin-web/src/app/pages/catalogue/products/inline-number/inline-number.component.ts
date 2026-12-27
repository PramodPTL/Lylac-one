import { Component, ElementRef, EventEmitter, Input, Output, ViewChild } from '@angular/core';

/** A number in a table that turns into a box when pressed. Enter or leaving the box saves, Esc does not. */
@Component({
  selector: 'ngx-inline-number',
  templateUrl: './inline-number.component.html',
  styleUrls: ['./inline-number.component.scss'],
  standalone: false,
})
export class InlineNumberComponent {
  @Input() value: number;
  /** Already translated: names the product and the field. */
  @Input() label: string;
  @Input() decimals = false;
  @Input() min = 0;
  /** Already translated: what is wrong with a refused number. */
  @Input() rule: string;
  @Input() busy = false;
  @Output() changed = new EventEmitter<number>();

  @ViewChild('box') box: ElementRef<HTMLInputElement>;
  @ViewChild('opener') opener: ElementRef<HTMLButtonElement>;

  editing = false;
  wrong = false;

  open() {
    this.editing = true;
    this.wrong = false;
    setTimeout(() => this.box?.nativeElement.select());
  }

  /** `focus` is set when the keyboard ended the edit, so it goes back to the number. */
  save(text: string, focus = false) {
    if (!this.editing) {
      return;
    }
    const number = Number(text);
    this.wrong = !text.trim() || !(number >= this.min) || (!this.decimals && !Number.isInteger(number));
    if (this.wrong) {
      return;
    }
    this.close(focus);
    if (number !== Number(this.value)) {
      this.changed.emit(number);
    }
  }

  close(focus = false) {
    this.editing = this.wrong = false;
    if (focus) {
      setTimeout(() => this.opener?.nativeElement.focus());
    }
  }
}
