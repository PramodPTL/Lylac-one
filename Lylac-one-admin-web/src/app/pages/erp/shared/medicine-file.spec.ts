import { guessColumns } from './file-import/columns';
import { parseCsv } from './file-import/spreadsheet';
import {
  FILE_SAMPLE, isIncomplete, MEDICINE_FIELDS, MedicineDefaults, medicinesOf, unitsOfText,
} from './medicine-file';

describe('a file of medicines', () => {
  const none: MedicineDefaults = { gst: null, hsn: '', prescription: true };
  const read = (text: string, defaults = none) => {
    const [header, ...rows] = parseCsv(text);
    return medicinesOf(rows, guessColumns(header, MEDICINE_FIELDS), defaults);
  };

  it('reads the sample it offers', () => {
    const [tablet, syrup] = read(FILE_SAMPLE).medicines.map(m => m.medicine);
    expect(tablet).toEqual(jasmine.objectContaining({
      name: 'Example Tablet 500', gstRate: 5, prescriptionRequired: false, drugSchedule: 'OTC', baseUnit: 'TABLET',
      packs: [{ unitCode: 'STRIP', factor: 10 }, { unitCode: 'BOX', factor: 100 }] }));
    expect(syrup).toEqual(jasmine.objectContaining({
      name: 'Example Syrup, 100 ml', prescriptionRequired: true, strength: null, baseUnit: 'BOTTLE', packs: [] }));
  });

  it('reads a public list with other columns, without its price and its discontinued medicines', () => {
    const file = read('id,name,price(₹),Is_discontinued,manufacturer_name,type,pack_size_label,short_composition1,'
      + 'short_composition2\n'
      + '1,Example 625 Tablet,200,FALSE,Example Pharma,allopathy,strip of 10 tablets,A (500mg),B (125mg)\n'
      + '2,Old Syrup,90,TRUE,Example Pharma,allopathy,bottle of 100 ml Syrup,C,\n'
      + '3,example 625  tablet,201,FALSE,EXAMPLE PHARMA,allopathy,strip of 10 tablets,,',
      { ...none, gst: 5, hsn: '3004' });
    expect(file.discontinued).toBe(1);
    expect(file.repeated).toBe(1);
    expect(file.medicines.length).toBe(1);
    expect(file.medicines[0].row).toBe(2);
    expect(file.medicines[0].medicine).toEqual(jasmine.objectContaining({
      name: 'Example 625 Tablet', manufacturer: 'Example Pharma', composition: 'A (500mg) + B (125mg)', hsnCode: '3004',
      gstRate: 5, prescriptionRequired: true, baseUnit: 'TABLET', packs: [{ unitCode: 'STRIP', factor: 10 }] }));
  });

  it('asks for a prescription unless the file or the person says no', () => {
    const rx = (text: string, prescription: boolean) =>
      read(text, { ...none, prescription }).medicines.map(m => m.medicine.prescriptionRequired);
    expect(rx('name,rx\nA,yes\nB,no\nC,\nD,maybe', true)).toEqual([true, false, true, true]);
    expect(rx('name\nA', false)).toEqual([false]);
  });

  it('understands packs in words, and guesses nothing it does not know', () => {
    expect(unitsOfText('strip of 15 tablet sr'))
      .toEqual({ baseUnit: 'TABLET', packs: [{ unitCode: 'STRIP', factor: 15 }] });
    expect(unitsOfText('strip of 1 Tablet')).toEqual({ baseUnit: 'TABLET', packs: [] });
    expect(unitsOfText('tube of 15 gm Cream'))
      .toEqual({ baseUnit: 'TUBE', contentQuantity: 15, contentUnit: 'G', packs: [] });
    expect(unitsOfText('vial of 1 Injection')).toEqual({ baseUnit: 'VIAL', packs: [] });
    expect(unitsOfText('bottle of 30 tablets')).toEqual({ baseUnit: 'BOTTLE', packs: [] });
    for (const text of ['packet of 4 tablets', 'strip of 10 lozenges', '10 X 10', '', null]) {
      expect(unitsOfText(text)).toEqual({});
    }
  });

  it('never guesses a number it cannot read, and says what is not ready for a pharmacy', () => {
    const [a] = read('GST,Name,Strip size\nfive,A,10.5').medicines;
    expect(a.medicine).toEqual(jasmine.objectContaining({ gstRate: -1, packs: [{ unitCode: 'STRIP', factor: -1 }] }));
    expect(read('name,gst,base unit,schedule\nA,12%,TABLET,Schedule H1').medicines[0].medicine)
      .toEqual(jasmine.objectContaining({ gstRate: 12, drugSchedule: 'H1' }));
    expect(isIncomplete({ name: 'A', baseUnit: 'TABLET' })).toBeTrue();
    expect(isIncomplete({ name: 'A', baseUnit: 'TABLET', gstRate: 0 })).toBeFalse();
  });
});
