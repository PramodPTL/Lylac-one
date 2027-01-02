/**
 * Reads the rows of a CSV or Excel (.xlsx) file in the browser, and writes rows as CSV. An .xlsx file is a zip of
 * XML parts; the browser can unpack those itself, so no library is needed. The sheet is read as it is unpacked,
 * because one with lakhs of rows is far larger unpacked than the file.
 */

/** Why a file could not be read. The text of each is ERP.FILE.<code>. */
export type SheetProblem = 'OLD_EXCEL' | 'UNREADABLE' | 'TOO_LONG';

export class SheetError extends Error {
  constructor(readonly code: SheetProblem) {
    super(code);
  }
}

/** More rows than this are not a list somebody means to load. */
export const MAX_SHEET_ROWS = 500_000;

/** Rows of a CSV text; a cell in quotes may hold commas, quotes ("") and line breaks. */
export const parseCsv = (text: string): string[][] => {
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = '';
  let quoted = false;
  const s = (text ?? '').replace(/^\uFEFF/, '');
  const endRow = () => {
    row.push(cell.trim());
    cell = '';
    if (row.some(c => c)) {
      rows.push(row);
    }
    row = [];
  };
  for (let i = 0; i < s.length; i++) {
    const ch = s[i];
    if (quoted) {
      if (ch !== '"') {
        cell += ch;
      } else if (s[i + 1] === '"') {
        cell += '"';
        i++;
      } else {
        quoted = false;
      }
    } else if (ch === '"' && !cell.trim()) {
      cell = '';
      quoted = true;
    } else if (ch === ',') {
      row.push(cell.trim());
      cell = '';
    } else if (ch === '\n' || ch === '\r') {
      if (ch === '\r' && s[i + 1] === '\n') {
        i++;
      }
      endRow();
    } else {
      cell += ch;
    }
  }
  endRow();
  return rows;
};

/** Rows as CSV text. */
export const toCsv = (rows: (string | number | null | undefined)[][]): string => rows.map(row => row.map(v => {
  const s = v === null || v === undefined ? '' : String(v);
  return /[",\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}).join(',')).join('\r\n') + '\r\n';

// ---------------------------------------------------------------- the zip

interface Part {
  method: number;
  size: number;
  at: number;
}

/** Where each part of the zip is, from the directory at its end. */
const partsOf = async (file: Blob): Promise<Map<string, Part>> => {
  const tailAt = Math.max(0, file.size - 65_557);
  const tail = new DataView(await file.slice(tailAt).arrayBuffer());
  let end = tail.byteLength - 22;
  while (end >= 0 && tail.getUint32(end, true) !== 0x06054b50) {
    end--;
  }
  if (end < 0) {
    throw new SheetError('UNREADABLE');
  }
  const count = tail.getUint16(end + 10, true);
  const at = tail.getUint32(end + 16, true);
  const directory = new DataView(await file.slice(at, at + tail.getUint32(end + 12, true)).arrayBuffer());
  const names = new TextDecoder();
  const parts = new Map<string, Part>();
  for (let i = 0, p = 0; i < count; i++) {
    const nameLength = directory.getUint16(p + 28, true);
    const name = names.decode(new Uint8Array(directory.buffer, p + 46, nameLength));
    parts.set(name.toLowerCase(), {
      method: directory.getUint16(p + 10, true), size: directory.getUint32(p + 20, true),
      at: directory.getUint32(p + 42, true),
    });
    p += 46 + nameLength + directory.getUint16(p + 30, true) + directory.getUint16(p + 32, true);
  }
  return parts;
};

/** The unpacked text of a part, piece by piece. */
const piecesOf = async function* (file: Blob, part: Part): AsyncGenerator<string> {
  const head = new DataView(await file.slice(part.at, part.at + 30).arrayBuffer());
  const from = part.at + 30 + head.getUint16(26, true) + head.getUint16(28, true);
  const packed = file.slice(from, from + part.size).stream();
  const reader = (part.method === 0 ? packed
    : packed.pipeThrough(new DecompressionStream('deflate-raw') as ReadableWritablePair<Uint8Array, Uint8Array>))
    .getReader();
  const decoder = new TextDecoder();
  try {
    for (let r = await reader.read(); !r.done; r = await reader.read()) {
      yield decoder.decode(r.value, { stream: true });
    }
    yield decoder.decode();
  } finally {
    reader.cancel().catch(() => undefined);
  }
};

/** Each piece of a part up to and with a closing tag, such as every `<row>…</row>`. */
const elementsOf = async function* (file: Blob, part: Part, tag: string): AsyncGenerator<string> {
  const close = new RegExp(`</(?:\\w+:)?${tag}>`, 'g');
  let rest = '';
  for await (const piece of piecesOf(file, part)) {
    rest += piece;
    let from = 0;
    close.lastIndex = 0;
    for (let m = close.exec(rest); m; m = close.exec(rest)) {
      yield rest.slice(from, close.lastIndex);
      from = close.lastIndex;
    }
    rest = rest.slice(from);
  }
};

// ---------------------------------------------------------------- the workbook

type NumberKind = 'date' | 'percent' | 'number';

const xmlOf = async (file: Blob, part: Part | undefined): Promise<Document | null> => {
  if (!part) {
    return null;
  }
  let text = '';
  for await (const piece of piecesOf(file, part)) {
    text += piece;
  }
  return new DOMParser().parseFromString(text, 'application/xml');
};

const all = (doc: Document | Element | null, tag: string): Element[] =>
  doc ? Array.from(doc.getElementsByTagNameNS('*', tag)) : [];

const NAMED: Record<string, string> = { lt: '<', gt: '>', amp: '&', quot: '"', apos: '\'' };

const decoded = (s: string): string => s
  .replace(/&(?:#x([0-9a-f]+)|#(\d+)|(\w+));/gi, (whole, hex, dec, name) =>
    hex ? String.fromCodePoint(parseInt(hex, 16)) : dec ? String.fromCodePoint(+dec) : NAMED[name] ?? whole)
  .replace(/_x([0-9a-f]{4})_/gi, (_, hex) => String.fromCharCode(parseInt(hex, 16)));

/** The text of a cell that may be written in several styles; a reading aid (`rPh`) is not part of it. */
const wordsOf = (xml: string): string =>
  [...xml.replace(/<(?:\w+:)?rPh\b[\s\S]*?<\/(?:\w+:)?rPh>/g, '')
    .matchAll(/<(?:\w+:)?t(?:\s[^>]*)?>([\s\S]*?)<\/(?:\w+:)?t>/g)].map(m => decoded(m[1])).join('');

/** A number as somebody would type it: 8901234567890 and not 8.90123456789E+12, 5 for 5%, 2027-03-31 for a date. */
const numberText = (value: string, kind: NumberKind, from1904: boolean): string => {
  const n = Number(value);
  if (value.trim() === '' || !Number.isFinite(n)) {
    return value;
  }
  if (kind === 'date' && n >= 1) {
    // day 1 is 1 January 1900; Excel also counts a 29 February 1900 that never was
    const days = Math.floor(n) + (from1904 ? 1462 : 0);
    return new Date(Date.UTC(1899, 11, 30) + days * 86_400_000).toISOString().slice(0, 10);
  }
  return String(kind === 'percent' ? +(n * 100).toFixed(6) : n);
};

const CELL = /<(?:\w+:)?c\b([^>]*?)(?:\/>|>([\s\S]*?)<\/(?:\w+:)?c>)/g;
const VALUE = /<(?:\w+:)?v\b[^>]*>([\s\S]*?)<\/(?:\w+:)?v>/;

const cellsOf = (row: string, shared: string[], kinds: NumberKind[], from1904: boolean): string[] => {
  const out: string[] = [];
  for (const [, attributes, inside] of row.matchAll(CELL)) {
    const at = /\br="([A-Z]+)\d+"/.exec(attributes);
    const column = at ? [...at[1]].reduce((n, c) => n * 26 + c.charCodeAt(0) - 64, 0) - 1 : out.length;
    while (out.length < column) {
      out.push('');
    }
    const type = /\bt="(\w+)"/.exec(attributes)?.[1] ?? 'n';
    const value = VALUE.exec(inside ?? '')?.[1] ?? '';
    const kind = kinds[+(/\bs="(\d+)"/.exec(attributes)?.[1] ?? 0)] ?? 'number';
    out[column] = (type === 's' ? shared[+value] ?? ''
      : type === 'inlineStr' ? wordsOf(inside ?? '')
      : type === 'e' ? ''
      : type === 'b' ? (value === '1' ? 'yes' : 'no')
      : type === 'n' ? numberText(value, kind, from1904)
      : decoded(value)).trim();
  }
  return out;
};

/** What the number in a cell of each style means. */
const kindsOf = (styles: Document | null): NumberKind[] => {
  const formats = new Map(all(styles, 'numFmt')
    .map(f => [+f.getAttribute('numFmtId'), f.getAttribute('formatCode') ?? '']));
  return all(all(styles, 'cellXfs')[0] ?? null, 'xf').map(xf => {
    const id = +(xf.getAttribute('numFmtId') ?? 0);
    // words in quotes, colours and locales in brackets, and escaped characters are not part of the pattern
    const code = (formats.get(id) ?? '').replace(/"[^"]*"|\[[^\]]*\]|\\./g, '');
    if (id === 9 || id === 10 || code.includes('%')) {
      return 'percent';
    }
    return (id >= 14 && id <= 17) || id === 22 || /[dy]/i.test(code) ? 'date' : 'number';
  });
};

const readXlsx = async (file: Blob): Promise<string[][]> => {
  const parts = await partsOf(file);
  const book = await xmlOf(file, parts.get('xl/workbook.xml'));
  const links = await xmlOf(file, parts.get('xl/_rels/workbook.xml.rels'));
  const sheet = all(book, 'sheet').find(s => !/hidden/i.test(s.getAttribute('state') ?? ''));
  const id = Array.from(sheet?.attributes ?? []).find(a => a.localName === 'id' && a.name !== 'id')?.value;
  const target = all(links, 'Relationship').find(r => r.getAttribute('Id') === id)?.getAttribute('Target') ?? '';
  const part = parts.get((target.startsWith('/') ? target.slice(1) : `xl/${target}`).toLowerCase());
  if (!part) {
    throw new SheetError('UNREADABLE');
  }
  const kinds = kindsOf(await xmlOf(file, parts.get('xl/styles.xml')));
  const from1904 = /^(1|true)$/.test(all(book, 'workbookPr')[0]?.getAttribute('date1904') ?? '');
  const shared: string[] = [];
  const strings = parts.get('xl/sharedstrings.xml');
  if (strings) {
    for await (const item of elementsOf(file, strings, 'si')) {
      shared.push(wordsOf(item));
    }
  }
  const rows: string[][] = [];
  for await (const row of elementsOf(file, part, 'row')) {
    const cells = cellsOf(row, shared, kinds, from1904);
    if (cells.some(c => c)) {
      rows.push(cells);
      if (rows.length > MAX_SHEET_ROWS) {
        throw new SheetError('TOO_LONG');
      }
    }
  }
  return rows;
};

// ---------------------------------------------------------------- any file

/** UTF-8, or the Windows code page that Excel's plain "CSV" is saved in. */
const textOf = (bytes: ArrayBuffer): string => {
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(bytes);
  } catch {
    return new TextDecoder('windows-1252').decode(bytes);
  }
};

/** The rows of the file's first sheet, without empty rows; the first row should name the columns. */
export const readSheet = async (file: Blob): Promise<string[][]> => {
  const start = new Uint8Array(await file.slice(0, 4).arrayBuffer());
  const starts = (...bytes: number[]) => bytes.every((b, i) => start[i] === b);
  // the format of .xls, and of an .xlsx with a password
  if (starts(0xd0, 0xcf, 0x11, 0xe0)) {
    throw new SheetError('OLD_EXCEL');
  }
  let rows: string[][];
  if (starts(0x50, 0x4b, 0x03, 0x04)) {
    try {
      rows = await readXlsx(file);
    } catch (e) {
      throw e instanceof SheetError ? e : new SheetError('UNREADABLE');
    }
  } else {
    rows = parseCsv(textOf(await file.arrayBuffer()));
  }
  if (rows.length > MAX_SHEET_ROWS) {
    throw new SheetError('TOO_LONG');
  }
  return rows;
};
