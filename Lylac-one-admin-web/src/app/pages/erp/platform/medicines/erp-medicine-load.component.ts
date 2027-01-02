import { Component, EventEmitter, OnDestroy, Output } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { ColumnMatch, isMatched, matchFor, rememberColumns } from '../../shared/file-import/columns';
import { readSheet, SheetError, toCsv } from '../../shared/file-import/spreadsheet';
import { Medicine } from '../../shared/medicine';
import {
  FILE_SAMPLE, FileMedicine, isIncomplete, MEDICINE_FIELDS, MedicineDefaults, MedicineFile, medicinesOf,
} from '../../shared/medicine-file';

/** The most medicines the API takes at once; a longer file goes in parts of this size. */
const PART = 2000;
const KIND = 'MEDICINES';

interface LoadedLine {
  line: number;
  name: string;
  outcome: 'ADDED' | 'SKIPPED' | 'REFUSED';
  message: string;
}

/** One pass over the medicines, a check or a save, part by part. */
interface Pass {
  check: boolean;
  medicines: FileMedicine[];
  /** How many were sent and answered. */
  done: number;
  added: FileMedicine[];
  skipped: number;
  refused: { row: number; name: string; message: string }[];
}

/**
 * Loads many medicines from a CSV or Excel file with any columns. The person matches the columns, the file is
 * checked, and nothing is saved until they agree. A medicine already in the list is never overwritten, so a load
 * that stopped halfway can be run again.
 */
@Component({
  selector: 'ngx-erp-medicine-load',
  templateUrl: './erp-medicine-load.component.html',
  styleUrls: ['../../shared/erp-add-form.scss', './erp-medicine-load.component.scss'],
  standalone: false,
})
export class ErpMedicineLoadComponent implements OnDestroy {
  @Output() loaded = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  readonly fields = MEDICINE_FIELDS;
  fileName = '';
  reading = false;
  header: string[] = [];
  rows: string[][] = [];
  match: ColumnMatch = {};
  defaults: MedicineDefaults = { gst: null, hsn: '', prescription: true };
  file: MedicineFile = null;
  checked: Pass = null;
  saving: Pass = null;
  /** Medicines that will be in the list, but that pharmacies cannot add yet. */
  incomplete = 0;
  failure = '';
  private call: Subscription = null;

  constructor(private erp: ErpService, private translate: TranslateService) { }

  get busy(): boolean {
    return this.reading || !!this.call;
  }

  get matched(): boolean {
    return isMatched(MEDICINE_FIELDS, this.match);
  }

  /** The pass that is under way, or that stopped before its end. */
  get pass(): Pass | null {
    const pass = this.saving ?? this.checked;
    return pass && pass.done < pass.medicines.length ? pass : null;
  }

  get isChecked(): boolean {
    return !!this.checked && !this.pass;
  }

  ngOnDestroy() {
    this.call?.unsubscribe();
  }

  sample() {
    this.download(FILE_SAMPLE, 'medicines-sample.csv');
  }

  choose(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) {
      return;
    }
    this.fileName = file.name;
    this.header = [];
    this.changed();
    this.reading = true;
    readSheet(file).then(rows => this.open(rows), e =>
      this.failure = this.translate.instant('ERP.FILE.' + (e instanceof SheetError ? e.code : 'UNREADABLE')))
      .finally(() => this.reading = false);
    input.value = '';
  }

  /** Shows the columns of the file's rows. */
  open([header, ...rows]: string[][]) {
    this.changed();
    if (!rows.length) {
      this.failure = this.translate.instant('ERP.MED.NO_LINES');
      return;
    }
    this.header = header;
    this.rows = rows;
    this.match = matchFor(KIND, header, MEDICINE_FIELDS);
  }

  /** A new match or default: what was checked before no longer holds. */
  changed() {
    this.file = null;
    this.checked = null;
    this.saving = null;
    this.failure = '';
  }

  /** Reads the rows as medicines and asks the API what would happen to each. */
  check() {
    this.changed();
    rememberColumns(KIND, this.header, this.match);
    this.file = medicinesOf(this.rows, this.match, { ...this.defaults, gst: this.defaults.gst ?? null });
    if (!this.file.medicines.length) {
      this.failure = this.translate.instant('ERP.MED.NO_LINES');
      return;
    }
    this.checked = this.newPass(true, this.file.medicines);
    this.go();
  }

  save() {
    if (this.isChecked && this.checked.added.length && !this.busy) {
      this.saving = this.newPass(false, this.checked.added);
      this.go();
    }
  }

  /** Sends the next part, and the one after it, until all are sent. Also carries on after a stop or a failure. */
  go() {
    const pass = this.pass;
    if (!pass) {
      this.call = null;
      if (this.saving) {
        this.loaded.emit();
      } else {
        this.incomplete = this.checked.added.filter(m => isIncomplete(m.medicine)).length;
      }
      return;
    }
    this.failure = '';
    const part = pass.medicines.slice(pass.done, pass.done + PART);
    const medicines: Medicine[] = part.map(m => m.medicine);
    this.call = new Subscription();
    this.call.add(this.erp.postQuietly('/platform/products/load', { medicines, check: pass.check }).subscribe(lines => {
      for (const l of asList<LoadedLine>(lines)) {
        const sent = part[l.line - 1];
        if (l.outcome === 'ADDED') {
          pass.added.push(sent);
        } else if (l.outcome === 'SKIPPED') {
          pass.skipped++;
        } else {
          pass.refused.push({ row: sent.row, name: l.name, message: l.message });
        }
      }
      pass.done += part.length;
      this.go();
    }, e => {
      this.call = null;
      this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
    }));
  }

  /** Stops after what is already saved; `go` carries on from there. */
  stop() {
    this.call?.unsubscribe();
    this.call = null;
  }

  close() {
    this.stop();
    (this.saving?.done ? this.loaded : this.cancelled).emit();
  }

  refusedFile() {
    // a text that starts like a formula is shown as text when the file is opened in Excel
    const safe = (v: string) => /^[=+\-@]/.test(v ?? '') ? `'${v}` : v;
    this.download(toCsv([['row', 'name', 'problem'],
      ...this.checked.refused.map(r => [r.row, safe(r.name), r.message])]), 'medicines-left-out.csv');
  }

  private newPass(check: boolean, medicines: FileMedicine[]): Pass {
    return { check, medicines, done: 0, added: [], skipped: 0, refused: [] };
  }

  private download(text: string, name: string) {
    this.erp.open(new Blob(['\uFEFF' + text], { type: 'text/csv' }), name);
  }
}
