import { Component, EventEmitter, Input, Output } from '@angular/core';

import { ColumnMatch, FileField } from './columns';

/** Lets the person say which column of their file holds each of our fields, with the first row as an example. */
@Component({
  selector: 'ngx-erp-column-match',
  templateUrl: './erp-column-match.component.html',
  styleUrls: ['./erp-column-match.component.scss'],
  standalone: false,
})
export class ErpColumnMatchComponent {
  @Input() fields: FileField[] = [];
  @Input() header: string[] = [];
  /** The first row under the headings. */
  @Input() example: string[] = [];
  @Input() match: ColumnMatch = {};
  @Input() disabled = false;
  @Output() matchChange = new EventEmitter<ColumnMatch>();

  /** `strip_size` as "Strip size": the same words as in the sample file. */
  label(key: string): string {
    const words = key.replace(/_/g, ' ').replace(/\b(hsn|gst|gstin|sku|mrp)\b/g, w => w.toUpperCase());
    return words[0].toUpperCase() + words.slice(1);
  }

  choose(key: string, column: string) {
    this.matchChange.emit({ ...this.match, [key]: +column });
  }
}
