import {
  ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, EventEmitter, HostListener, Input, OnInit, Output,
} from '@angular/core';

import { ErpService } from '../../../services/erp.service';

/**
 * The dropdown of batches one bill line can be sold from, soonest expiry first. Read when it opens, as stock
 * changes during the day.
 */
@Component({
  selector: 'ngx-erp-batch-choice',
  templateUrl: './erp-batch-choice.component.html',
  styleUrls: ['./erp-batch-choice.component.scss'],
  changeDetection: ChangeDetectionStrategy.OnPush,
  standalone: false,
})
export class ErpBatchChoiceComponent implements OnInit {
  @Input() productId: number;
  /** The batch the line has now, or null when the backend takes the one that expires first. */
  @Input() chosenId: number = null;
  /** The unit the line is sold in; the API counts and prices a batch in the smallest unit, baseUnit. */
  @Input() unit = '';
  @Input() factor = 1;
  @Input() baseUnit = '';
  @Output() chosen = new EventEmitter<any>();

  batches: any[] = [];
  state: 'loading' | 'ready' | 'failed' = 'loading';

  constructor(private erp: ErpService, private cdr: ChangeDetectorRef, private host: ElementRef<HTMLElement>) { }

  @HostListener('keydown.arrowdown', ['$event', '1'])
  @HostListener('keydown.arrowup', ['$event', '-1'])
  move(event: Event, step: number) {
    event.preventDefault();
    const rows = Array.from(this.host.nativeElement.querySelectorAll('button'));
    rows[rows.indexOf(document.activeElement as HTMLButtonElement) + step]?.focus();
  }

  ngOnInit() {
    this.load();
  }

  load() {
    this.state = 'loading';
    this.erp.getQuietly('/inventory/batches', { productId: this.productId }).subscribe(list => {
      // the API gives the soonest expiry first, and 0 available for a batch that may not be sold
      this.batches = (list || []).filter(b => b.available > 0);
      this.show('ready');
    }, () => this.show('failed'));
  }

  /** The stock of a batch in the line's unit, with what is left over: 4 STRIP + 5 TABLET. */
  stock(batch: any): string {
    const [whole, loose] = [Math.floor(batch.available / this.factor), batch.available % this.factor];
    return [whole && `${whole} ${this.unit || ''}`, loose && `${loose} ${this.baseUnit || ''}`]
      .filter(Boolean).join(' + ');
  }

  private show(state: 'ready' | 'failed') {
    this.state = state;
    this.cdr.markForCheck();
    setTimeout(() => (this.host.nativeElement.querySelector('[aria-pressed=true]')
      || this.host.nativeElement.querySelector('button'))?.['focus']());
  }
}
