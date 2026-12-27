import {
  ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, EventEmitter, Input, OnInit, Output,
} from '@angular/core';

import { ErpService } from '../../../services/erp.service';

/** The batches one bill line can be sold from. Read when it opens, as stock changes during the day. */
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
  @Output() chosen = new EventEmitter<any>();

  batches: any[] = [];
  state: 'loading' | 'ready' | 'failed' = 'loading';

  constructor(private erp: ErpService, private cdr: ChangeDetectorRef, private host: ElementRef<HTMLElement>) { }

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

  private show(state: 'ready' | 'failed') {
    this.state = state;
    this.cdr.markForCheck();
    setTimeout(() => (this.host.nativeElement.querySelector('[aria-pressed=true]')
      || this.host.nativeElement.querySelector('button'))?.['focus']());
  }
}
