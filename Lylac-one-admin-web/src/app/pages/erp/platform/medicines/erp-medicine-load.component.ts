import { Component, EventEmitter, Output } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { FILE_SAMPLE, Medicine, medicinesOf } from '../../shared/medicine';

/** The most medicines the API takes at once. */
const LIMIT = 2000;

interface LoadedLine {
  line: number;
  name: string;
  outcome: 'ADDED' | 'SKIPPED' | 'REFUSED';
  message: string;
}

/**
 * Loads many medicines from a CSV file. The file is checked first and nothing is saved until the person agrees;
 * a medicine already in the list is never overwritten.
 */
@Component({
  selector: 'ngx-erp-medicine-load',
  templateUrl: './erp-medicine-load.component.html',
  styleUrls: ['../../shared/erp-add-form.scss'],
  standalone: false,
})
export class ErpMedicineLoadComponent {
  @Output() loaded = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  fileName = '';
  result: LoadedLine[] = null;
  busy = false;
  failure = '';
  private medicines: Medicine[] = [];

  constructor(private erp: ErpService, private translate: TranslateService) { }

  get added(): number {
    return this.count('ADDED');
  }

  get skipped(): number {
    return this.count('SKIPPED');
  }

  /** The lines that cannot be added; the file's first row is its header, so line 1 is row 2. */
  get refused(): LoadedLine[] {
    return (this.result ?? []).filter(l => l.outcome === 'REFUSED').map(l => ({ ...l, line: l.line + 1 }));
  }

  sample() {
    this.erp.open(new Blob(['\uFEFF' + FILE_SAMPLE], { type: 'text/csv' }), 'medicines-sample.csv');
  }

  choose(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) {
      return;
    }
    this.fileName = file.name;
    file.text().then(text => this.check(text), () => this.failure = this.translate.instant('ERP.FAILED'));
    input.value = '';
  }

  /** Reads the file and asks the API what would happen to each line. */
  check(text: string) {
    this.result = null;
    this.failure = '';
    const read = medicinesOf(text);
    this.medicines = read.medicines;
    if (read.missing || !read.medicines.length) {
      this.failure = this.translate.instant(read.missing ? 'ERP.MED.NO_HEADER' : 'ERP.MED.NO_LINES');
    } else if (read.medicines.length > LIMIT) {
      this.failure = this.translate.instant('ERP.MED.TOO_MANY', { limit: LIMIT });
    } else {
      this.send(true, lines => this.result = lines);
    }
  }

  save() {
    if (this.added && !this.busy) {
      this.send(false, () => this.loaded.emit());
    }
  }

  private send(check: boolean, then: (lines: LoadedLine[]) => void) {
    this.busy = true;
    this.erp.postQuietly('/platform/products/load', { medicines: this.medicines, check }).subscribe(lines => {
      this.busy = false;
      then(asList<LoadedLine>(lines));
    }, e => {
      this.busy = false;
      this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
    });
  }

  private count(outcome: string): number {
    return (this.result ?? []).filter(l => l.outcome === outcome).length;
  }
}
