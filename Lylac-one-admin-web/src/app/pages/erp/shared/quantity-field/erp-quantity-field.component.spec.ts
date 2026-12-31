import { ErpQuantityFieldComponent } from './erp-quantity-field.component';

describe('ErpQuantityFieldComponent', () => {
  let field: ErpQuantityFieldComponent;
  let sent: number[];

  beforeEach(() => {
    field = new ErpQuantityFieldComponent();
    field.baseUnit = 'TABLET';
    field.unitPacks = [{ unitCode: 'STRIP', factor: 12 }];
    sent = [];
    field.valueChange.subscribe(v => sent.push(v));
  });

  it('splits a quantity into strips and loose tablets', () => {
    field.value = 103;
    field.ngOnChanges();
    expect([field.pack.code, field.packs, field.loose]).toEqual(['STRIP', 8, 7]);
  });

  it('sends packs and loose units as base units, so the API is unchanged', () => {
    field.ngOnChanges();
    field.packs = 2;
    field.emit();
    field.loose = 5;
    field.emit();
    expect(sent).toEqual([24, 29]);
  });

  it('keeps what was typed when the same total comes back', () => {
    field.ngOnChanges();
    field.packs = 0;
    field.loose = 30;
    field.emit();
    field.value = 30;
    field.ngOnChanges();
    expect([field.packs, field.loose]).toEqual([0, 30]);
  });

  it('is one box of base units with no pack, and may take a change below zero', () => {
    field.unitPacks = [];
    field.allowNegative = true;
    field.value = -4;
    field.ngOnChanges();
    expect([field.pack, field.loose]).toEqual([undefined, -4]);
    field.loose = 6;
    field.emit();
    expect(sent).toEqual([6]);
  });
});
