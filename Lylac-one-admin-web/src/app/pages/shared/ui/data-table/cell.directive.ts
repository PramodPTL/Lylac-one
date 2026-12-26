import { Directive, Input, TemplateRef } from '@angular/core';

/** Own content for one column of a data table: `<ng-template ngxCell="status" let-row>…</ng-template>`. */
@Directive({ selector: '[ngxCell]', standalone: false })
export class CellDirective {
  /** The `key` of the column. */
  @Input() ngxCell: string;

  constructor(public template: TemplateRef<{ $implicit: any }>) { }
}
