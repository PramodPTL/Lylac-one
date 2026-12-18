import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { NbDialogService } from '@nebular/theme';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { StoreService } from '../services/store.service';
import { SecurityService } from '../../shared/services/security.service';
import { ShowcaseDialogComponent } from '../../shared/components/showcase-dialog/showcase-dialog.component';
import {
  MAX_LINES, StockImportResult, StockSettings, countLines, skippedGroups, toCountedAt, toThreshold,
} from './stock-import';

/** Largest file the page reads; 5,000 lines of SKU and count fit well inside it. */
const MAX_FILE_BYTES = 1024 * 1024;

/**
 * A store's stock counts (ADR 0022): the low-stock level, a CSV import by SKU and the key a
 * pharmacy system uses to send counts by itself. Talks to /api/v1/private/store/{code}/stock.
 */
@Component({
  selector: 'ngx-store-stock',
  templateUrl: './store-stock.component.html',
  styleUrls: ['./store-stock.component.scss'],
  standalone: false,
})
export class StoreStockComponent implements OnInit {
  code: string;
  loading = false;
  loadFailed = false;
  selectedItem = '4';
  maxLines = MAX_LINES;
  sidemenuLinks = [
    { id: '0', title: 'Store branding', key: 'COMPONENTS.STORE_BRANDING', link: 'store-branding' },
    { id: '1', title: 'Store home page', key: 'COMPONENTS.STORE_LANDING', link: 'store-landing' },
    { id: '2', title: 'Store details', key: 'COMPONENTS.STORE_DETAILS', link: 'store' },
    { id: '3', title: 'Delivery settings', key: 'COMPONENTS.STORE_DELIVERY', link: 'store-delivery' },
    { id: '4', title: 'Stock import', key: 'COMPONENTS.STORE_STOCK', link: 'store-stock' },
  ];

  settings: StockSettings = {};
  threshold = '';
  savingThreshold = false;

  csv = '';
  fileName = '';
  countedAtLocal = '';
  importing = false;
  result: StockImportResult | null = null;

  /** Only superadmin, admin and retailer admins may make or remove the key (catalogue admins may import). */
  canManageKey = false;
  keyBusy = false;
  newKey: string | null = null;

  constructor(
    private storeService: StoreService,
    private securityService: SecurityService,
    private dialogService: NbDialogService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private router: Router,
    private activatedRoute: ActivatedRoute,
  ) {}

  ngOnInit() {
    this.code = this.activatedRoute.snapshot.paramMap.get('code');
    try {
      this.canManageKey = this.securityService.isAnAdmin();
    } catch (e) {
      this.canManageKey = false;
    }
    this.load();
  }

  load() {
    this.loading = true;
    this.loadFailed = false;
    this.storeService.getStockSettings(this.code)
      .subscribe(settings => {
        this.applySettings(settings);
        this.loading = false;
      }, () => {
        this.loadFailed = true;
        this.loading = false;
      });
  }

  route(link) {
    this.router.navigate(['pages/store-management/' + link + '/', this.code]);
  }

  get lineCount(): number {
    return countLines(this.csv);
  }

  get countedAt(): string | null {
    return toCountedAt(this.countedAtLocal);
  }

  get thresholdValid(): boolean {
    return toThreshold(this.threshold) !== undefined;
  }

  get skipped() {
    return skippedGroups(this.result);
  }

  get canImport(): boolean {
    return !this.importing && this.lineCount > 0 && this.lineCount <= MAX_LINES && this.countedAt !== null;
  }

  saveThreshold() {
    const value = toThreshold(this.threshold);
    if (value === undefined) {
      this.toastr.error(this.translate.instant('STORE_STOCK.THRESHOLD_INVALID'));
      return;
    }
    this.savingThreshold = true;
    this.storeService.updateStockSettings(this.code, { lowStockThreshold: value })
      .subscribe(saved => {
        this.applySettings(saved);
        this.savingThreshold = false;
        this.toastr.success(this.translate.instant('STORE_STOCK.THRESHOLD_SAVED'));
      }, error => {
        this.savingThreshold = false;
        this.toastr.error(error?.error?.message || this.translate.instant('STORE_STOCK.SAVE_FAILED'));
      });
  }

  /** Reads a chosen CSV file into the text box, so the admin can see it before importing. */
  chooseFile(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    if (!file) {
      return;
    }
    if (file.size > MAX_FILE_BYTES) {
      this.toastr.error(this.translate.instant('STORE_STOCK.FILE_TOO_BIG'));
      input.value = '';
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      this.csv = String(reader.result || '');
      this.fileName = file.name;
      this.result = null;
    };
    reader.onerror = () => this.toastr.error(this.translate.instant('STORE_STOCK.FILE_UNREADABLE'));
    reader.readAsText(file);
    input.value = '';
  }

  importCounts() {
    if (!this.canImport) {
      return;
    }
    this.importing = true;
    this.result = null;
    this.storeService.importStockCsv(this.code, this.csv, this.countedAt)
      .subscribe(result => {
        this.result = result;
        this.importing = false;
        this.toastr.success(this.translate.instant('STORE_STOCK.IMPORTED', { updated: result?.updated || 0 }));
      }, error => {
        this.importing = false;
        this.toastr.error(error?.error?.message || this.translate.instant('STORE_STOCK.IMPORT_FAILED'));
      });
  }

  makeKey() {
    const question = this.settings.keySet ? 'STORE_STOCK.REPLACE_KEY_QUESTION' : 'STORE_STOCK.NEW_KEY_QUESTION';
    this.confirm(question, () => {
      this.keyBusy = true;
      this.storeService.newStockKey(this.code)
        .subscribe(key => {
          this.newKey = key?.key || null;
          this.settings = { ...this.settings, keySet: true, keyCreated: key?.created || null };
          this.keyBusy = false;
        }, error => {
          this.keyBusy = false;
          this.toastr.error(error?.error?.message || this.translate.instant('STORE_STOCK.KEY_FAILED'));
        });
    });
  }

  removeKey() {
    this.confirm('STORE_STOCK.REMOVE_KEY_QUESTION', () => {
      this.keyBusy = true;
      this.storeService.removeStockKey(this.code)
        .subscribe(() => {
          this.newKey = null;
          this.settings = { ...this.settings, keySet: false, keyCreated: null };
          this.keyBusy = false;
          this.toastr.success(this.translate.instant('STORE_STOCK.KEY_REMOVED'));
        }, error => {
          this.keyBusy = false;
          this.toastr.error(error?.error?.message || this.translate.instant('STORE_STOCK.KEY_FAILED'));
        });
    });
  }

  copyKey() {
    if (!this.newKey || !navigator.clipboard) {
      return;
    }
    navigator.clipboard.writeText(this.newKey)
      .then(() => this.toastr.success(this.translate.instant('STORE_STOCK.KEY_COPIED')))
      .catch(() => this.toastr.error(this.translate.instant('STORE_STOCK.KEY_COPY_FAILED')));
  }

  private confirm(questionKey: string, then: () => void) {
    this.dialogService.open(ShowcaseDialogComponent, {
      context: { title: '', text: '', actionText: this.translate.instant(questionKey) },
    }).onClose.subscribe(yes => {
      if (yes) {
        then();
      }
    });
  }

  private applySettings(settings: StockSettings | null) {
    this.settings = settings || {};
    const value = this.settings.lowStockThreshold;
    this.threshold = value === null || value === undefined ? '' : String(value);
  }
}
