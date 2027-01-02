import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import {
  CONTENT_UNITS, factorOf, onlineUnit, PackRow, packProblems, presetOf, PRODUCT_TYPES, ProductType, summary, UNIT_CODES,
  UnitCode, UnitSetup,
} from './unit-setup';

/**
 * Sets up a product's units in one place (units plan, phase 2): base unit, packs ("1 BOX holds 10 STRIP"),
 * content ("10 ML") and loose sale, with a line that sums it up. On Add product it edits the setup that the form
 * sends. On the product page ({@link live}) saved packs keep their size: a new pack is added, a pack removed and
 * its barcode or sale changed through the outputs, which the page sends to the API.
 */
@Component({
  selector: 'ngx-erp-unit-setup',
  templateUrl: './erp-unit-setup.component.html',
  styleUrls: ['./erp-unit-setup.component.scss'],
  standalone: false,
})
export class ErpUnitSetupComponent implements OnInit {
  @Input() setup: UnitSetup;
  /** The product exists: saved packs are changed one at a time through the outputs. */
  @Input() live = false;
  /** Offers the product type buttons that fill in the usual setup. */
  @Input() types = false;
  @Input() disabled = false;
  /** For the shared medicine list: no pack barcodes and no loose sale, which each pharmacy sets for itself. */
  @Input() shared = false;
  /** The shop price of one online unit, for the summary line. */
  @Input() shopPrice: number = null;
  @Output() changed = new EventEmitter<UnitSetup>();
  @Output() packAdded = new EventEmitter<PackRow>();
  @Output() packRemoved = new EventEmitter<PackRow>();
  @Output() packChanged = new EventEmitter<PackRow>();

  readonly typeNames = PRODUCT_TYPES.map(t => t.type);
  readonly contentUnits = CONTENT_UNITS;
  codes: UnitCode[] = UNIT_CODES;
  /** On the product page, the pack being typed before it is added. */
  draft: PackRow = null;

  constructor(private erp: ErpService) { }

  get baseCodes(): string[] {
    return this.withCurrent(this.codes.filter(c => c.base && c.code !== 'UNIT').map(c => c.code), this.setup?.baseUnit);
  }

  get packCodes(): string[] {
    return this.codes.filter(c => c.pack).map(c => c.code);
  }

  get problems(): string[] {
    return this.setup ? packProblems(this.live ? this.withDraft() : this.setup) : [];
  }

  get line() {
    return summary(this.setup);
  }

  get online() {
    return onlineUnit(this.setup);
  }

  ngOnInit() {
    this.erp.getQuietly('/catalog/unit-codes').subscribe(codes => {
      const list = asList<UnitCode>(codes);
      if (list.length) {
        this.codes = list;
      }
    }, () => { });
  }

  /** The units a pack may hold: the base unit and the other packs. */
  holdable(row: PackRow): string[] {
    return [this.setup.baseUnit, ...this.setup.packs.filter(p => p !== row && p.unitCode).map(p => p.unitCode)];
  }

  factor(code: string): number {
    return factorOf(this.live ? this.withDraft() : this.setup, code);
  }

  pickType(type: ProductType) {
    Object.assign(this.setup, presetOf(type));
    this.emit();
  }

  /** A new base unit: packs that held the old one now hold the new one. */
  baseChanged(unit: string) {
    const old = this.setup.baseUnit;
    this.setup.baseUnit = unit;
    this.setup.packs.filter(p => p.of === old).forEach(p => p.of = unit);
    this.emit();
  }

  addRow() {
    const row: PackRow = { unitCode: '', holds: 10, of: this.setup.baseUnit, barcode: '', sellable: true };
    if (this.live) {
      this.draft = row;
    } else {
      this.setup.packs = [...this.setup.packs, row];
      this.emit();
    }
  }

  removeRow(row: PackRow) {
    if (this.live && row.id) {
      this.packRemoved.emit(row);
      return;
    }
    this.setup.packs = this.setup.packs.filter(p => p !== row);
    this.setup.packs.filter(p => p.of === row.unitCode).forEach(p => p.of = this.setup.baseUnit);
    this.emit();
  }

  /** On the product page, sends the typed pack to be added; the page clears it once saved. */
  saveDraft() {
    if (this.draft && !this.problems.length) {
      this.packAdded.emit(this.draft);
    }
  }

  clearDraft() {
    this.draft = null;
  }

  rowChanged(row: PackRow) {
    if (this.live && row.id) {
      this.packChanged.emit(row);
    } else {
      this.emit();
    }
  }

  emit() {
    this.changed.emit(this.setup);
  }

  private withDraft(): UnitSetup {
    return this.draft ? { ...this.setup, packs: [...this.setup.packs, this.draft] } : this.setup;
  }

  private withCurrent(list: string[], current: string): string[] {
    return current && !list.includes(current) ? [current, ...list] : list;
  }
}
