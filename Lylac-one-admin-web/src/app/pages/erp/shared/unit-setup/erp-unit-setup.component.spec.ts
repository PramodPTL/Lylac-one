import { of } from 'rxjs';

import { ErpUnitSetupComponent } from './erp-unit-setup.component';
import { presetOf } from './unit-setup';

describe('ErpUnitSetupComponent', () => {
  let form: ErpUnitSetupComponent;

  beforeEach(() => {
    form = new ErpUnitSetupComponent({ getQuietly: () => of([{ code: 'TABLET', base: true, pack: false },
      { code: 'BOTTLE', base: true, pack: false }, { code: 'STRIP', base: true, pack: true }]) } as any);
    form.setup = presetOf('TABLET');
    form.ngOnInit();
  });

  it('fills in the usual setup of a product type, still editable', () => {
    const changes: any[] = [];
    form.changed.subscribe(s => changes.push(s));
    form.pickType('SYRUP');
    expect(form.setup.baseUnit).toBe('BOTTLE');
    expect(form.setup.contentUnit).toBe('ML');
    expect(form.setup.packs).toEqual([]);
    expect(changes.length).toBe(1);
  });

  it('offers the listed units, keeping a saved name that is not on the list', () => {
    expect(form.baseCodes).toEqual(['TABLET', 'BOTTLE', 'STRIP']);
    form.setup.baseUnit = 'TABS';
    expect(form.baseCodes[0]).toBe('TABS');
    expect(form.packCodes).toEqual(['STRIP']);
  });

  it('moves packs that held the old base unit to the new one, and frees packs that held a removed pack', () => {
    form.baseChanged('CAPSULE');
    expect(form.setup.packs[0].of).toBe('CAPSULE');
    form.removeRow(form.setup.packs[0]);
    expect(form.setup.packs.map(p => [p.unitCode, p.of])).toEqual([['BOX', 'CAPSULE']]);
  });

  it('on the product page, sends a new pack, a removed one and a changed one to the page', () => {
    const added: any[] = [];
    const removed: any[] = [];
    const changed: any[] = [];
    form.live = true;
    form.setup.packs = [{ id: 3, unitCode: 'STRIP', holds: 10, of: 'TABLET', sellable: true }];
    form.packAdded.subscribe(r => added.push(r));
    form.packRemoved.subscribe(r => removed.push(r));
    form.packChanged.subscribe(r => changed.push(r));
    form.addRow();
    expect(form.setup.packs.length).toBe(1);
    form.draft.unitCode = 'BOX';
    form.draft.of = 'STRIP';
    expect(form.factor('BOX')).toBe(100);
    form.saveDraft();
    form.removeRow(form.setup.packs[0]);
    form.rowChanged(form.setup.packs[0]);
    expect(added.map(r => r.unitCode)).toEqual(['BOX']);
    expect(removed.map(r => r.id)).toEqual([3]);
    expect(changed.map(r => r.id)).toEqual([3]);
  });
});
